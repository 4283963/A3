package main

import (
	"log"
	"time"
	"bioinf-api-gateway/config"
	"bioinf-api-gateway/internal/handler"
	"bioinf-api-gateway/internal/rabbitmq"
	"bioinf-api-gateway/internal/storage"
	"github.com/gin-contrib/cors"
	"github.com/gin-gonic/gin"
)

func main() {
	if err := config.LoadConfig(); err != nil {
		log.Fatalf("Failed to load config: %v", err)
	}

	if err := rabbitmq.InitRabbitMQ(); err != nil {
		log.Fatalf("Failed to initialize RabbitMQ: %v", err)
	}
	defer rabbitmq.Close()

	if err := storage.InitStorage(); err != nil {
		log.Fatalf("Failed to initialize storage: %v", err)
	}

	r := gin.Default()

	r.MaxMultipartMemory = 2 << 30

	r.Use(cors.New(cors.Config{
		AllowOrigins:     []string{"*"},
		AllowMethods:     []string{"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"},
		AllowHeaders:     []string{"Origin", "Content-Type", "Content-Length", "Accept-Encoding"},
		ExposeHeaders:    []string{"Content-Length"},
		AllowCredentials: true,
		MaxAge:           12 * time.Hour,
	}))

	r.Use(requestLogger())

	r.POST("/api/v1/upload", handler.UploadHandler)
	r.POST("/api/v1/upload/complete", handler.CompleteUploadHandler)
	r.GET("/api/v1/tasks/:id", handler.GetTaskStatus)
	r.GET("/api/v1/uploads/:upload_id/status", handler.GetUploadStatus)
	r.GET("/health", func(c *gin.Context) {
		c.JSON(200, gin.H{"status": "healthy"})
	})

	log.Printf("API Gateway starting on port 8080 (max upload: 2GB)")
	if err := r.Run(":8080"); err != nil {
		log.Fatalf("Failed to start server: %v", err)
	}
}

func requestLogger() gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()
		path := c.Request.URL.Path

		c.Next()

		latency := time.Since(start)
		status := c.Writer.Status()
		clientIP := c.ClientIP()
		method := c.Request.Method

		log.Printf("[%s] %s %s %d %v", clientIP, method, path, status, latency)
	}
}
