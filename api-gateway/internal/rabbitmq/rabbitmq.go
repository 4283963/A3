package rabbitmq

import (
	"context"
	"encoding/json"
	"log"
	"bioinf-api-gateway/config"
	amqp "github.com/rabbitmq/amqp091-go"
)

type TaskMessage struct {
	TaskID      string `json:"task_id"`
	FilePath    string `json:"file_path"`
	FileName    string `json:"file_name"`
	ChunkIndex  int    `json:"chunk_index"`
	TotalChunks int    `json:"total_chunks"`
	FileSize    int64  `json:"file_size"`
}

var (
	conn    *amqp.Connection
	channel *amqp.Channel
)

const TaskQueue = "bioinf_tasks"

func InitRabbitMQ() error {
	var err error
	conn, err = amqp.Dial(config.AppConfig.RabbitMQURL)
	if err != nil {
		return err
	}

	channel, err = conn.Channel()
	if err != nil {
		return err
	}

	_, err = channel.QueueDeclare(
		TaskQueue,
		true,
		false,
		false,
		false,
		nil,
	)
	if err != nil {
		return err
	}

	log.Println("RabbitMQ initialized successfully")
	return nil
}

func PublishTask(task TaskMessage) error {
	ctx := context.Background()

	body, err := json.Marshal(task)
	if err != nil {
		return err
	}

	err = channel.PublishWithContext(
		ctx,
		"",
		TaskQueue,
		false,
		false,
		amqp.Publishing{
			DeliveryMode: amqp.Persistent,
			ContentType:  "application/json",
			Body:         body,
		},
	)
	if err != nil {
		return err
	}

	log.Printf("Task published: %s", task.TaskID)
	return nil
}

func Close() {
	if channel != nil {
		channel.Close()
	}
	if conn != nil {
		conn.Close()
	}
}
