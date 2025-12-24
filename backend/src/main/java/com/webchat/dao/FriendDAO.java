package com.webchat.dao;

import com.webchat.model.User;
import com.webchat.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FriendDAO {

    public boolean sendFriendRequest(int senderId, int receiverId) {
        String sql = "INSERT INTO friend_requests (sender_id, receiver_id) VALUES (?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, senderId);
            pstmt.setInt(2, receiverId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public boolean handleFriendRequest(int requestId, String status) {
        String sql = "UPDATE friend_requests SET status = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, status);
            pstmt.setInt(2, requestId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public void addFriendship(int userId1, int userId2) {
        String sql = "INSERT INTO friendships (user_id, friend_id) VALUES (?, ?), (?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, userId1);
            pstmt.setInt(2, userId2);
            pstmt.setInt(3, userId2);
            pstmt.setInt(4, userId1);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<FriendRequest> getPendingRequests(int userId) {
        List<FriendRequest> requests = new ArrayList<>();
        String sql = "SELECT fr.id, fr.sender_id, fr.create_time, u.username, u.nickname, u.avatar_url " +
                     "FROM friend_requests fr " +
                     "JOIN users u ON fr.sender_id = u.id " +
                     "WHERE fr.receiver_id = ? AND fr.status = 'PENDING'";
        // Note: created_at in schema, assume create_time in query needs to match schema
        // Schema: created_at
        sql = sql.replace("create_time", "created_at");

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    FriendRequest req = new FriendRequest();
                    req.setId(rs.getInt("id"));
                    req.setSenderId(rs.getInt("sender_id"));
                    req.setSenderUsername(rs.getString("username"));
                    req.setSenderNickname(rs.getString("nickname"));
                    req.setSenderAvatarUrl(rs.getString("avatar_url"));
                    req.setCreatedAt(rs.getTimestamp("created_at"));
                    requests.add(req);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return requests;
    }

    public List<User> getFriends(int userId) {
        List<User> friends = new ArrayList<>();
        String sql = "SELECT u.* FROM friendships f " +
                     "JOIN users u ON f.friend_id = u.id " +
                     "WHERE f.user_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    User user = new User();
                    user.setId(rs.getInt("id"));
                    user.setUsername(rs.getString("username"));
                    user.setNickname(rs.getString("nickname"));
                    user.setGender(rs.getString("gender"));
                    user.setAvatarUrl(rs.getString("avatar_url"));
                    friends.add(user);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return friends;
    }
    
    // Helper class for FriendRequest
    public static class FriendRequest {
        private int id;
        private int senderId;
        private String senderUsername;
        private String senderNickname;
        private String senderAvatarUrl;
        private Timestamp createdAt;
        
        // Getters and Setters
        public int getId() { return id; }
        public void setId(int id) { this.id = id; }
        public int getSenderId() { return senderId; }
        public void setSenderId(int senderId) { this.senderId = senderId; }
        public String getSenderUsername() { return senderUsername; }
        public void setSenderUsername(String senderUsername) { this.senderUsername = senderUsername; }
        public String getSenderNickname() { return senderNickname; }
        public void setSenderNickname(String senderNickname) { this.senderNickname = senderNickname; }
        public String getSenderAvatarUrl() { return senderAvatarUrl; }
        public void setSenderAvatarUrl(String senderAvatarUrl) { this.senderAvatarUrl = senderAvatarUrl; }
        public Timestamp getCreatedAt() { return createdAt; }
        public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    }
    
    public FriendRequest getRequestById(int requestId) {
        String sql = "SELECT * FROM friend_requests WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
             
             pstmt.setInt(1, requestId);
             try (ResultSet rs = pstmt.executeQuery()) {
                 if (rs.next()) {
                     FriendRequest req = new FriendRequest();
                     req.setId(rs.getInt("id"));
                     req.setSenderId(rs.getInt("sender_id"));
                     // ... other fields not strictly needed for logic, but good to have
                     return req;
                 }
             }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
}
