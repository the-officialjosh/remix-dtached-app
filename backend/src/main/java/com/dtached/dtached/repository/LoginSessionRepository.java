package com.dtached.dtached.repository;

import com.dtached.dtached.model.LoginSession;
import com.dtached.dtached.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoginSessionRepository extends JpaRepository<LoginSession, Long> {

    List<LoginSession> findTop10ByUserOrderByCreatedAtDesc(User user);

    boolean existsByUserAndIpAddress(User user, String ipAddress);
}
