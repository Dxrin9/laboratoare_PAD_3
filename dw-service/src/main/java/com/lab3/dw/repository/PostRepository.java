package com.lab3.dw.repository;

import com.lab3.dw.model.Post;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends MongoRepository<Post, String> {

    // Căutare cu paginare (sortat descrescător după createdAt)
    List<Post> findByUserIdOrderByCreatedAtDesc(String userId);
    
    // Incrementare atomică a like-urilor (thread-safe!)
    @Query("{ '_id': ?0 }")
    @Update("{ '$inc': { 'likesCount': ?1 } }")
    void incrementLikes(String postId, int delta);
}