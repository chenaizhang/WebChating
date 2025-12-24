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
import java.util.concurrent.ConcurrentHashMap;

@ServerEndpoint(value = "/ws", configurator = HttpSessionConfigurator.class)
public class ChatEndpoint {
    private static final Map<Integer, Session> userSessions = new ConcurrentHashMap<>();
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
                userSessions.put(this.currentUser.getId(), session);
                System.out.println("User connected: " + this.currentUser.getUsername());
            } else {
                try {
                    session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Unauthorized"));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        } else {
             // Try to see if we can get user from query param if session is missing (fallback)
             // But for now, require session.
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

                            Session memberSession = userSessions.get(memberId);
                            if (memberSession != null && memberSession.isOpen()) {
                                // Important: msgMap contains "groupId" so frontend knows where to route it
                                System.out.println("Sending group msg to user: " + memberId);
                                memberSession.getBasicRemote().sendText(mapper.writeValueAsString(msgMap));
                            } else {
                                System.out.println("User " + memberId + " is offline or session closed");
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
                        }

                        Session receiverSession = userSessions.get(receiverId);
                        if (receiverSession != null && receiverSession.isOpen()) {
                            receiverSession.getBasicRemote().sendText(mapper.writeValueAsString(msgMap));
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
            userSessions.remove(currentUser.getId());
            System.out.println("User disconnected: " + currentUser.getUsername());
        }
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        throwable.printStackTrace();
    }
    
    // Method to send notification from other parts of the app (e.g. Servlet)
    public static void sendNotification(int receiverId, Map<String, Object> payload) {
        Session session = userSessions.get(receiverId);
        if (session != null && session.isOpen()) {
            try {
                session.getBasicRemote().sendText(mapper.writeValueAsString(payload));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
