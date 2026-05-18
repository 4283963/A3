package config

import (
	"os"
	"github.com/spf13/viper"
)

type Config struct {
	RabbitMQURL string
	StoragePath string
	ServerPort  string
}

var AppConfig Config

func LoadConfig() error {
	viper.AutomaticEnv()

	AppConfig = Config{
		RabbitMQURL: getEnv("RABBITMQ_URL", "amqp://admin:admin123@localhost:5672/"),
		StoragePath: getEnv("STORAGE_PATH", "./uploads"),
		ServerPort:  getEnv("SERVER_PORT", "8080"),
	}

	return nil
}

func getEnv(key, defaultValue string) string {
	value := os.Getenv(key)
	if value == "" {
		return defaultValue
	}
	return value
}
