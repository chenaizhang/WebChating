package com.webchat.dao;

import com.webchat.model.Message;
import com.webchat.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ConversationDAO {

    public int getOrCreatePrivateConversationId(int userId1, int userId2) {
        // Try to find existing conversation
        String sql = "SELECT cp1.conversation_id FROM conversation_participants cp1 " +
                     "JOIN conversation_participants cp2 ON cp1.conversation_id = cp2.conversation_id " +
                     "JOIN conversations c ON cp1.conversation_id = c.id " +
                     "WHERE cp1.user_id = ? AND cp2.user_id = ? AND c.type = 'PRIVATE'";
        
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, userId1);
            pstmt.setInt(2, userId2);
            
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("conversation_id");
                }
            }
            
            // If not exists, create new one
            // Transaction
            conn.setAutoCommit(false);
            try {
                // 1. Create conversation
                String createConvSql = "INSERT INTO conversations (type) VALUES ('PRIVATE')";
                int conversationId = -1;
                try (PreparedStatement createStmt = conn.prepareStatement(createConvSql, Statement.RETURN_GENERATED_KEYS)) {
                    createStmt.executeUpdate();
                    try (ResultSet keys = createStmt.getGeneratedKeys()) {
                        if (keys.next()) conversationId = keys.getInt(1);
                    }
                }
                
                if (conversationId != -1) {
                    // 2. Add participants
                    String addPartSql = "INSERT INTO conversation_participants (conversation_id, user_id) VALUES (?, ?), (?, ?)";
                    try (PreparedStatement partStmt = conn.prepareStatement(addPartSql)) {
                        partStmt.setInt(1, conversationId);
                        partStmt.setInt(2, userId1);
                        partStmt.setInt(3, conversationId);
                        partStmt.setInt(4, userId2);
                        partStmt.executeUpdate();
                    }
                    conn.commit();
                    return conversationId;
                }
                conn.rollback();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }

    public int getOrCreateGroupConversationId(int groupId) {
        // Find existing conversation linked to this group
        String sql = "SELECT id FROM conversations WHERE related_group_id = ? AND type = 'GROUP'";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, groupId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
            
            // Create if not exists
             String createSql = "INSERT INTO conversations (type, related_group_id) VALUES ('GROUP', ?)";
             try (PreparedStatement createStmt = conn.prepareStatement(createSql, Statement.RETURN_GENERATED_KEYS)) {
                 createStmt.setInt(1, groupId);
                 createStmt.executeUpdate();
                 try (ResultSet keys = createStmt.getGeneratedKeys()) {
                     if (keys.next()) return keys.getInt(1);
                 }
             }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }
}
