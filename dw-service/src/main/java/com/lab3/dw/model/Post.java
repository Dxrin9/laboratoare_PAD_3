package com.lab3.dw.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "posts")
// Index compus pentru citiri rapide pe feed-ul unui utilizator
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
@CompoundIndex(name = "created_idx", def = "{'createdAt': -1}")
public class Post {
    
    @Id
    private String id;
    
    private String userId;
    private String text;
    
    // Denormalizare: numărăm like-urile direct în document (citire rapidă)
    private int likesCount;
    
    // Embedded comments (citire rapidă a unui post complet)
    @Builder.Default
    private List<Comment> comments = new ArrayList<>();
    
    private Instant createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Comment {
        private String userId;
        private String text;
        private Instant createdAt;
    }
}