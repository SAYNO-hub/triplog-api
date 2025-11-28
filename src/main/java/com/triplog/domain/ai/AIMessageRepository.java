package com.triplog.domain.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AIMessageRepository extends JpaRepository<AIMessage, Long> {

    List<AIMessage> findByConversationOrderByCreatedAtAsc(AIConversation conversation);

    Optional<AIMessage> findFirstByConversationAndRoleOrderByCreatedAtDesc(
        AIConversation conversation,
        AIMessage.Role role
    );

    long countByConversation(AIConversation conversation);

    void deleteByConversationIn(List<AIConversation> conversations);
}
