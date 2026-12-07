package com.catalogstudio.promocampaign.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
@ConditionalOnProperty(name = "catalogstudio.messaging.enabled", havingValue = "true")
public class CampaignDispatchRabbitConfig {

    @Bean
    DirectExchange campaignDispatchExchange() {
        return new DirectExchange(CampaignDispatchQueues.EXCHANGE, true, false);
    }

    @Bean
    Queue campaignWaveBatchDlq() {
        return QueueBuilder.durable(CampaignDispatchQueues.WAVE_BATCH_DLQ).build();
    }

    @Bean
    Queue campaignWaveBatchQueue() {
        return QueueBuilder.durable(CampaignDispatchQueues.WAVE_BATCH_QUEUE)
                .withArgument("x-dead-letter-exchange", CampaignDispatchQueues.EXCHANGE)
                .withArgument("x-dead-letter-routing-key", CampaignDispatchQueues.WAVE_BATCH_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    Binding campaignWaveBatchBinding(Queue campaignWaveBatchQueue, DirectExchange campaignDispatchExchange) {
        return BindingBuilder.bind(campaignWaveBatchQueue)
                .to(campaignDispatchExchange)
                .with(CampaignDispatchQueues.WAVE_BATCH_ROUTING_KEY);
    }

    @Bean
    Binding campaignWaveBatchDlqBinding(Queue campaignWaveBatchDlq, DirectExchange campaignDispatchExchange) {
        return BindingBuilder.bind(campaignWaveBatchDlq)
                .to(campaignDispatchExchange)
                .with(CampaignDispatchQueues.WAVE_BATCH_DLQ_ROUTING_KEY);
    }
}
