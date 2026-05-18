package handler

import (
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"sort"
	"strconv"
	"sync"
	"bioinf-api-gateway/config"
	"bioinf-api-gateway/internal/rabbitmq"
	"bioinf-api-gateway/internal/storage"
	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
)

type UploadSession struct {
	UploadID    string
	FileName    string
	TotalChunks int
	ChunkSize   int64
	TotalSize   int64
	Received    map[int]bool
	Chunks      map[int]string
	Mutex       sync.Mutex
	CreatedAt   int64
}

type UploadResponse struct {
	TaskID      string `json:"task_id,omitempty"`
	UploadID    string `json:"upload_id"`
	FileName    string `json:"file_name"`
	ChunkIndex  int    `json:"chunk_index"`
	TotalChunks int    `json:"total_chunks"`
	Status      string `json:"status"`
	Message     string `json:"message,omitempty"`
}

type CompleteUploadRequest struct {
	UploadID string `json:"upload_id" binding:"required"`
}

type UploadStatusResponse struct {
	UploadID     string `json:"upload_id"`
	FileName     string `json:"file_name"`
	TotalChunks  int    `json:"total_chunks"`
	Received     int    `json:"received_chunks"`
	Progress     string `json:"progress"`
	Status       string `json:"status"`
	IsComplete   bool   `json:"is_complete"`
}

type TaskStatusResponse struct {
	TaskID string `json:"task_id"`
	Status string `json:"status"`
}

var (
	uploadSessions = make(map[string]*UploadSession)
	sessionsMutex  sync.RWMutex
)

func UploadHandler(c *gin.Context) {
	file, header, err := c.Request.FormFile("file")
	if err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "No file provided: " + err.Error()})
		return
	}
	defer file.Close()

	uploadID := c.DefaultPostForm("upload_id", "")
	chunkIndex, _ := strconv.Atoi(c.DefaultPostForm("chunk_index", "0"))
	totalChunks, _ := strconv.Atoi(c.DefaultPostForm("total_chunks", "1"))

	if totalChunks < 1 {
		c.JSON(http.StatusBadRequest, gin.H{"error": "Invalid total_chunks"})
		return
	}
	if chunkIndex < 0 || chunkIndex >= totalChunks {
		c.JSON(http.StatusBadRequest, gin.H{"error": "Invalid chunk_index"})
		return
	}

	var session *UploadSession

	if uploadID == "" {
		uploadID = uuid.New().String()
		session = &UploadSession{
			UploadID:    uploadID,
			FileName:    header.Filename,
			TotalChunks: totalChunks,
			TotalSize:   header.Size,
			Received:    make(map[int]bool),
			Chunks:      make(map[int]string),
		}
		sessionsMutex.Lock()
		uploadSessions[uploadID] = session
		sessionsMutex.Unlock()
	} else {
		sessionsMutex.RLock()
		var exists bool
		session, exists = uploadSessions[uploadID]
		sessionsMutex.RUnlock()

		if !exists {
			c.JSON(http.StatusNotFound, gin.H{"error": "Upload session not found"})
			return
		}

		if session.TotalChunks != totalChunks {
			c.JSON(http.StatusBadRequest, gin.H{"error": "Total chunks mismatch"})
			return
		}
	}

	session.Mutex.Lock()
	defer session.Mutex.Unlock()

	chunkFileName := fmt.Sprintf("%s_chunk_%d", uploadID, chunkIndex)
	chunkFilePath, _, err := storage.SaveFile(chunkFileName, file)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to save chunk: " + err.Error()})
		return
	}

	session.Received[chunkIndex] = true
	session.Chunks[chunkIndex] = chunkFilePath

	allReceived := len(session.Received) == session.TotalChunks

	response := UploadResponse{
		UploadID:    uploadID,
		FileName:    session.FileName,
		ChunkIndex:  chunkIndex,
		TotalChunks: totalChunks,
		Status:      "UPLOADED",
	}

	if allReceived {
		mergedFilePath, err := mergeChunks(session)
		if err != nil {
			c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to merge chunks: " + err.Error()})
			return
		}

		taskID := uuid.New().String()
		task := rabbitmq.TaskMessage{
			TaskID:      taskID,
			FilePath:    mergedFilePath,
			FileName:    session.FileName,
			ChunkIndex:  0,
			TotalChunks: 1,
			FileSize:    session.TotalSize,
		}

		if err := rabbitmq.PublishTask(task); err != nil {
			c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to queue task"})
			return
		}

		response.TaskID = taskID
		response.Status = "QUEUED"
		response.Message = "All chunks received, file merged and queued for processing"

		cleanupSession(uploadID)
	} else {
		response.Message = fmt.Sprintf("Chunk %d/%d uploaded successfully", chunkIndex+1, totalChunks)
	}

	c.JSON(http.StatusAccepted, response)
}

func CompleteUploadHandler(c *gin.Context) {
	var req CompleteUploadRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}

	sessionsMutex.RLock()
	session, exists := uploadSessions[req.UploadID]
	sessionsMutex.RUnlock()

	if !exists {
		c.JSON(http.StatusNotFound, gin.H{"error": "Upload session not found"})
		return
	}

	session.Mutex.Lock()
	defer session.Mutex.Unlock()

	if len(session.Received) != session.TotalChunks {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":         "Not all chunks received",
			"received":      len(session.Received),
			"total_chunks":  session.TotalChunks,
		})
		return
	}

	mergedFilePath, err := mergeChunks(session)
	if err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to merge chunks: " + err.Error()})
		return
	}

	taskID := uuid.New().String()
	task := rabbitmq.TaskMessage{
		TaskID:      taskID,
		FilePath:    mergedFilePath,
		FileName:    session.FileName,
		ChunkIndex:  0,
		TotalChunks: 1,
		FileSize:    session.TotalSize,
	}

	if err := rabbitmq.PublishTask(task); err != nil {
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to queue task"})
		return
	}

	cleanupSession(req.UploadID)

	c.JSON(http.StatusOK, gin.H{
		"task_id": taskID,
		"status":  "QUEUED",
		"message": "File merged successfully and queued for processing",
	})
}

func GetUploadStatus(c *gin.Context) {
	uploadID := c.Param("upload_id")

	sessionsMutex.RLock()
	session, exists := uploadSessions[uploadID]
	sessionsMutex.RUnlock()

	if !exists {
		c.JSON(http.StatusNotFound, gin.H{"error": "Upload session not found"})
		return
	}

	session.Mutex.Lock()
	defer session.Mutex.Unlock()

	received := len(session.Received)
	progress := fmt.Sprintf("%.1f%%", float64(received)/float64(session.TotalChunks)*100)
	isComplete := received == session.TotalChunks

	status := "UPLOADING"
	if isComplete {
		status = "COMPLETE"
	}

	c.JSON(http.StatusOK, UploadStatusResponse{
		UploadID:    uploadID,
		FileName:    session.FileName,
		TotalChunks: session.TotalChunks,
		Received:    received,
		Progress:    progress,
		Status:      status,
		IsComplete:  isComplete,
	})
}

func GetTaskStatus(c *gin.Context) {
	taskID := c.Param("id")

	c.JSON(http.StatusOK, TaskStatusResponse{
		TaskID: taskID,
		Status: "PENDING",
	})
}

func mergeChunks(session *UploadSession) (string, error) {
	mergedFileName := fmt.Sprintf("%s_merged_%s", session.UploadID, session.FileName)
	mergedFilePath := filepath.Join(config.AppConfig.StoragePath, mergedFileName)

	mergedFile, err := os.Create(mergedFilePath)
	if err != nil {
		return "", err
	}
	defer mergedFile.Close()

	var chunkIndices []int
	for idx := range session.Chunks {
		chunkIndices = append(chunkIndices, idx)
	}
	sort.Ints(chunkIndices)

	for _, idx := range chunkIndices {
		chunkPath := session.Chunks[idx]
		chunkFile, err := os.Open(chunkPath)
		if err != nil {
			return "", err
		}

		_, err = io.Copy(mergedFile, chunkFile)
		chunkFile.Close()
		if err != nil {
			return "", err
		}

		os.Remove(chunkPath)
	}

	return mergedFilePath, nil
}

func cleanupSession(uploadID string) {
	sessionsMutex.Lock()
	defer sessionsMutex.Unlock()

	if session, exists := uploadSessions[uploadID]; exists {
		for _, chunkPath := range session.Chunks {
			os.Remove(chunkPath)
		}
		delete(uploadSessions, uploadID)
	}
}
