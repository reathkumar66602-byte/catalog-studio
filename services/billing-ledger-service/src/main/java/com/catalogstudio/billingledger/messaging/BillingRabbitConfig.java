package com.catalogstudio.billingledger.messaging;

import com.catalogstudio.events.CatalogStudioExchanges;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "catalogstudio.billing-ledger.messaging-enabled", havingValue = "true", matchIfMissing = true)
public class BillingRabbitConfig {

    public static final String QUEUE_BILLING_ORDERS = "catalogstudio.billing.orders";

    @Bean
    public TopicExchange domainEventsExchange() {
        return new TopicExchange(CatalogStudioExchanges.DOMAIN_EVENTS, true, false);
    }

    @Bean
    public Queue billingOrdersQueue() {
        return new Queue(QUEUE_BILLING_ORDERS, true);
    }

    @Bean
    public Binding bindAcceptedOrders(Queue billingOrdersQueue, TopicExchange domainEventsExchange) {
        return BindingBuilder.bind(billingOrdersQueue)
                .to(domainEventsExchange)
                .with("wholesale.order.#");
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
