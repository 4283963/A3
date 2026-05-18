package storage

import (
	"io"
	"os"
	"path/filepath"
	"bioinf-api-gateway/config"
)

func InitStorage() error {
	return os.MkdirAll(config.AppConfig.StoragePath, 0755)
}

func SaveFile(filename string, reader io.Reader) (string, int64, error) {
	filePath := filepath.Join(config.AppConfig.StoragePath, filename)
	file, err := os.Create(filePath)
	if err != nil {
		return "", 0, err
	}
	defer file.Close()

	size, err := io.Copy(file, reader)
	if err != nil {
		os.Remove(filePath)
		return "", 0, err
	}

	return filePath, size, nil
}

func FileExists(filePath string) bool {
	_, err := os.Stat(filePath)
	return err == nil
}
