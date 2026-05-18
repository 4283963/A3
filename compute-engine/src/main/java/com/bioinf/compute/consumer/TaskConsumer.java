package com.bioinf.compute.consumer;

import com.bioinf.compute.model.TaskMessage;
import com.bioinf.compute.service.ComputeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskConsumer {

    private final ComputeService computeService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "bioinf_tasks", ackMode = "MANUAL")
    public void consumeTask(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            TaskMessage task = objectMapper.readValue(message, TaskMessage.class);
            log.info("Received task: {}", task.getTaskId());

            computeService.processTask(task.getTaskId(), task.getFilePath());

            channel.basicAck(deliveryTag, false);
            log.info("Task completed: {}", task.getTaskId());

        } catch (Exception e) {
            log.error("Error processing task: {}", e.getMessage(), e);
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (Exception ex) {
                log.error("Error sending nack: {}", ex.getMessage());
            }
        }
    }
}
