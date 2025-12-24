package com.webchat.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webchat.config.HttpSessionConfigurator;
import com.webchat.dao.ConversationDAO;
import com.webchat.dao.GroupDAO;
import com.webchat.dao.MessageDAO;
import com.webchat.model.Message;
import com.webchat.model.User;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.*;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;

@ServerEndpoint(value = "/ws", configurator = HttpSessionConfigurator.class)
public class ChatEndpoint {
    // Map<UserId, Set<Session>> to support multiple sessions per user
    private static final Map<Integer, Set<Session>> userSessions = new ConcurrentHashMap<>();
    private static final ObjectMapper mapper = new ObjectMapper();
    private final MessageDAO messageDAO = new MessageDAO();
    private final ConversationDAO conversationDAO = new ConversationDAO();
    private User currentUser;

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) {
        HttpSession httpSession = (HttpSession) config.getUserProperties().get("httpSession");
        if (httpSession != null) {
            this.currentUser = (User) httpSession.getAttribute("user");
            if (this.currentUser != null) {
                userSessions.computeIfAbsent(this.currentUser.getId(), k -> ConcurrentHashMap.newKeySet()).add(session);
                System.out.println("User connected: " + this.currentUser.getUsername() + ", Session: " + session.getId());
            } else {
                try {
                    session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        } else {
             try {
                 session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "No HTTP Session"));
             } catch (IOException e) {
                 e.printStackTrace();
             }
        }
    }

    @OnMessage
    public void onMessage(String messageJson, Session session) {
        if (currentUser == null) return;

        try {
            Map<String, Object> msgMap = mapper.readValue(messageJson, Map.class);
            String type = (String) msgMap.get("type");

            if ("CHAT".equals(type)) {
                String scope = (String) msgMap.get("scope"); // PRIVATE or GROUP
                String content = (String) msgMap.get("content");
                
                msgMap.put("senderId", currentUser.getId());
                msgMap.put("senderName", currentUser.getNickname());

                if ("GROUP".equals(scope)) {
                    Integer groupId = (Integer) msgMap.get("groupId");
                    if (groupId != null) {
                        // Persist Message
                        int conversationId = conversationDAO.getOrCreateGroupConversationId(groupId);
                        if (conversationId != -1) {
                            Message message = new Message();
                            message.setConversationId(conversationId);
                            message.setSenderId(currentUser.getId());
                            message.setType("TEXT");
                            message.setContent(content);
                            message.setFileUrl(null);
                            messageDAO.saveMessage(message);
                        }

                        // In real app, verify user is member of group
                        GroupDAO groupDAO = new GroupDAO(); // Instantiate per request or use singleton/dependency injection
                        java.util.List<Integer> memberIds = groupDAO.getGroupMemberIds(groupId);
                        
                        // Add logging
                        System.out.println("Processing GROUP chat for groupId: " + groupId + ", members: " + memberIds);

                        for (Integer memberId : memberIds) {
                            // Don't echo back to sender if you handle it optimistically in frontend, 
                            // but usually good to confirm. Here we skip sender to avoid dup if frontend is optimistic.
                            if (memberId.equals(currentUser.getId())) continue;

                            Set<Session> sessions = userSessions.getOrDefault(memberId, Collections.emptySet());
                            // Debugging: print status for every member
                            System.out.println("Checking user " + memberId + ": sessions count=" + sessions.size());
                            
                            if (!sessions.isEmpty()) {
                                for (Session s : sessions) {
                                    if (s.isOpen()) {
                                        s.getBasicRemote().sendText(mapper.writeValueAsString(msgMap));
                                        System.out.println("Sent group msg to user " + memberId + " on session " + s.getId());
                                    } else {
                                        System.out.println("Session " + s.getId() + " for user " + memberId + " is closed");
                                    }
                                }
                            } else {
                                System.out.println("User " + memberId + " is offline (no sessions)");
                            }
                        }
                    }
                } else {
                    // PRIVATE (Default)
                    Integer receiverId = (Integer) msgMap.get("receiverId");
                    if (receiverId != null) {
                        // Persist Message
                        int conversationId = conversationDAO.getOrCreatePrivateConversationId(currentUser.getId(), receiverId);
                        if (conversationId != -1) {
                            Message message = new Message();
                            message.setConversationId(conversationId);
                            message.setSenderId(currentUser.getId());
                            message.setType("TEXT");
                            message.setContent(content);
                            message.setFileUrl(null);
                            messageDAO.saveMessage(message);
                        } else {
                            System.out.println("Failed to create/get private conversation for users: " + currentUser.getId() + ", " + receiverId);
                        }

                        Set<Session> sessions = userSessions.getOrDefault(receiverId, Collections.emptySet());
                        if (!sessions.isEmpty()) {
                            for (Session s : sessions) {
                                if (s.isOpen()) {
                                    s.getBasicRemote().sendText(mapper.writeValueAsString(msgMap));
                                }
                            }
                        } else {
                            System.out.println("User " + receiverId + " is offline or session closed");
                        }
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @OnClose
    public void onClose(Session session) {
        if (currentUser != null) {
            Set<Session> sessions = userSessions.get(currentUser.getId());
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(currentUser.getId());
                }
            }
            System.out.println("User disconnected: " + currentUser.getUsername() + ", Session: " + session.getId());
        }
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        // Handle error and remove session if needed
        if (currentUser != null) {
            Set<Session> sessions = userSessions.get(currentUser.getId());
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(currentUser.getId());
                }
            }
        }
        throwable.printStackTrace();
    }
    
    // Method to send notification from other parts of the app (e.g. Servlet)
    public static void sendNotification(int receiverId, Map<String, Object> payload) {
        Set<Session> sessions = userSessions.getOrDefault(receiverId, Collections.emptySet());
        if (!sessions.isEmpty()) {
            try {
                String json = mapper.writeValueAsString(payload);
                for (Session s : sessions) {
                    if (s.isOpen()) {
                         s.getBasicRemote().sendText(json);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
