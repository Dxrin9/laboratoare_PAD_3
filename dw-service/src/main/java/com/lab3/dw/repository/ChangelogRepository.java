package com.lab3.dw.repository;

import com.lab3.dw.model.ChangelogEntry;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ChangelogRepository extends MongoRepository<ChangelogEntry, String> {
    List<ChangelogEntry> findByTimestampAfterOrderByTimestampAsc(Instant since);
    List<ChangelogEntry> findByEntityTypeAndTimestampAfterOrderByTimestampAsc(String entityType, Instant since);
}