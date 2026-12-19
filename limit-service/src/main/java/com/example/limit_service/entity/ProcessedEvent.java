package com.example.limit_service.entity;

import jakarta.persistence.*;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "processed_events")
@NoArgsConstructor
public class ProcessedEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String eventId;

    private LocalDateTime processedAt = LocalDateTime.now();

    public ProcessedEvent(String eventId) {
        this.eventId = eventId;
    }
}