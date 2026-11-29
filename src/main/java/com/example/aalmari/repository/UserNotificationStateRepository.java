package com.example.aalmari.repository;

import com.example.aalmari.model.UserNotificationState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserNotificationStateRepository extends JpaRepository<UserNotificationState, UserNotificationState.Key> {}

