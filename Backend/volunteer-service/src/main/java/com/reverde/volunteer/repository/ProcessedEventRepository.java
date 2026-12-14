package com.reverde.volunteer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.volunteer.domain.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {}
