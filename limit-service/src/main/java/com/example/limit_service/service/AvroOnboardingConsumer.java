package com.example.limit_service.service;

import com.corploan.avro.CorporateOnboardedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class AvroOnboardingConsumer {

    @KafkaListener(
            topics = "corporate-onboarded-avro",
            groupId = "limit-avro-group",
            containerFactory = "avroKafkaListenerContainerFactory"
    )
    public void onAvroEvent(CorporateOnboardedEvent event) {
        // 100% Compile-Time Type Safe! No json.get(...) strings!
        System.out.printf("[AVRO CONSUMER] corpId=%s | company=%s | limit=%d Cr | risk=%s%n",
                event.getCorpId(), event.getCompanyName(), event.getSanctionedLimitCr(), event.getRiskRating());
    }
}