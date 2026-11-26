package com.lab3.dw.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "changelog")
public class ChangelogEntry {

    @Id
    private String id;

    /** "post" sau "user" */
    @Indexed
    private String entityType;

    /** ID-ul entității modificate */
    @Indexed
    private String entityId;

    /** CREATE, UPDATE, DELETE */
    private Operation operation;

    /** Când s-a întâmplat */
    @Indexed
    private Instant timestamp;

    /** Snapshot-ul entității (JSON string) */
    private String data;

    public enum Operation {
        CREATE, UPDATE, DELETE
    }
}