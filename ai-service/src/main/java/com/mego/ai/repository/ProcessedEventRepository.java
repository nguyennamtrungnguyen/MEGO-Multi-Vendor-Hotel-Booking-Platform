package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEventEntity, String> {
}

