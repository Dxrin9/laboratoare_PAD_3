package com.lab3.dw.controller;

import com.lab3.common.dto.PostDto;
import com.lab3.dw.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final ChaosController chaosController;  // ← injectat

    @PostMapping(produces = {"application/json", "application/xml"})
    public ResponseEntity<PostDto> create(@RequestBody Map<String, String> body) {
        PostDto post = postService.create(body.get("userId"), body.get("text"));
        return ResponseEntity.status(HttpStatus.CREATED).body(post);
    }

    @GetMapping(value = "/{id}", produces = {"application/json", "application/xml"})
    public ResponseEntity<PostDto> getById(@PathVariable String id) {
        chaosController.applyDelay();
        PostDto post = postService.getById(id);
        if (post == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(post);
    }

    @GetMapping(produces = {"application/json", "application/xml"})
    public ResponseEntity<List<PostDto>> list(
            @RequestParam(required = false) String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        chaosController.applyDelay();
        
        if (userId == null || userId.isEmpty()) {
            // Feed global — toate postările
            return ResponseEntity.ok(postService.getAll(page, size));
        }
        // Feed per user
        return ResponseEntity.ok(postService.getByUser(userId, page, size));
    }

    @PutMapping(value = "/{id}", produces = {"application/json", "application/xml"})
    public ResponseEntity<PostDto> update(@PathVariable String id, @RequestBody Map<String, String> body) {
        PostDto post = postService.update(id, body.get("text"));
        if (post == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(post);
    }

    @PatchMapping("/{id}/like")
    public ResponseEntity<Void> like(@PathVariable String id) {
        postService.like(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        postService.delete(id);
        return ResponseEntity.noContent().build();
    }
}