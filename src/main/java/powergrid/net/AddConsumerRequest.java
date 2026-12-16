package powergrid.net;

import powergrid.model.ConsumerType;

// Тело запроса «подключить потребителя» (передаётся в формате JSON)
public record AddConsumerRequest(ConsumerType type, String name, double ratedPower) {
}
