package com.example.aalmari.controller;

import com.example.aalmari.service.NotificationService;
import com.example.aalmari.service.CustomerNotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<?> feed(HttpSession session,
                                  @RequestParam(defaultValue="CUSTOMER") String role,
                                  @RequestParam(defaultValue="false") boolean unreadOnly,
                                  @RequestParam(required=false) String category,
                                  @RequestParam(defaultValue="20") int limit,
                                  @RequestParam(required=false) String cursor) {
        Long userId = currentUser(session);
        if (userId == null) return ResponseEntity.status(401).body(Map.of("error","Please log in first."));
        String normalized = normalizeRole(role);
        if (!"CUSTOMER".equals(normalized) && !"VENDOR".equals(normalized))
            return ResponseEntity.status(403).body(Map.of("error","Invalid notification role."));
        return ResponseEntity.ok(service.feed(userId, normalized, unreadOnly, category, limit, cursor));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<?> unreadCount(HttpSession session,
                                         @RequestParam(defaultValue="CUSTOMER") String role) {
        Long userId=currentUser(session); if(userId==null)return ResponseEntity.status(401).body(Map.of("error","Please log in first."));
        String normalized=normalizeRole(role); long count=service.unreadCount(userId,normalized);
        return ResponseEntity.ok(Map.of("count", count, "badge", count>99?"99+":String.valueOf(count)));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<?> markRead(HttpSession session, @PathVariable Long id,
                                      @RequestParam(defaultValue="CUSTOMER") String role) {
        Long userId=currentUser(session); if(userId==null)return ResponseEntity.status(401).build();
        return service.markRead(userId, normalizeRole(role), id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<?> markSeen(HttpSession session,
                                      @RequestParam(defaultValue="CUSTOMER") String role) {
        Long userId=currentUser(session); if(userId==null)return ResponseEntity.status(401).build();
        service.markSeen(userId, normalizeRole(role));
        return ResponseEntity.noContent().build();
    }

    private Long currentUser(HttpSession session) { Object v=session.getAttribute("userId"); return v instanceof Number n?n.longValue():null; }
    private String normalizeRole(String role) { return role==null?"CUSTOMER":"VENDOR".equalsIgnoreCase(role)?"VENDOR":"CUSTOMER".equalsIgnoreCase(role)?"CUSTOMER":"INVALID"; }
}

