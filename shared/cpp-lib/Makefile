CC = g++
CFLAGS = -fPIC -O3 -std=c++17 -Wall
LDFLAGS = -shared
TARGET = libsmithwaterman.so

JAVA_HOME ?= $(shell dirname $$(dirname $$(readlink -f $$(which java))))
INCLUDES = -I$(JAVA_HOME)/include -I$(JAVA_HOME)/include/linux -I$(JAVA_HOME)/include/darwin

SRCS = SmithWaterman.cpp
OBJS = $(SRCS:.cpp=.o)

all: $(TARGET)

$(TARGET): $(OBJS)
	$(CC) $(LDFLAGS) -o $@ $^

%.o: %.cpp
	$(CC) $(CFLAGS) $(INCLUDES) -c $< -o $@

clean:
	rm -f $(OBJS) $(TARGET)

.PHONY: all clean
