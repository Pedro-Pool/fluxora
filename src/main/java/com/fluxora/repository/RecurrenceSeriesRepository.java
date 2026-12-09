package com.fluxora.repository;

import com.fluxora.entity.RecurrenceSeries;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RecurrenceSeriesRepository extends JpaRepository<RecurrenceSeries, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT rs
            FROM RecurrenceSeries rs
            WHERE rs.id = :id
            """)
    Optional<RecurrenceSeries> findByIdForUpdate(
            @Param("id") Long id
    );

}
