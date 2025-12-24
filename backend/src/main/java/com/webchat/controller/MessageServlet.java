package com.webchat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webchat.dao.ConversationDAO;
import com.webchat.dao.MessageDAO;
import com.webchat.model.ApiResponse;
import com.webchat.model.Message;
import com.webchat.model.User;
import com.webchat.util.ResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Collections;

@WebServlet("/api/message/*")
public class MessageServlet extends HttpServlet {
    private final MessageDAO messageDAO = new MessageDAO();
    private final ConversationDAO conversationDAO = new ConversationDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User currentUser = (User) req.getSession().getAttribute("user");
        if (currentUser == null) {
            ResponseUtil.writeJson(resp, ApiResponse.error(401, "Unauthorized"));
            return;
        }

        String pathInfo = req.getPathInfo();
        if ("/history".equals(pathInfo)) {
            String type = req.getParameter("type"); // PRIVATE or GROUP
            String targetIdStr = req.getParameter("targetId");

            if (type == null || targetIdStr == null) {
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Missing parameters"));
                return;
            }

            int targetId;
            try {
                targetId = Integer.parseInt(targetIdStr);
            } catch (NumberFormatException e) {
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Invalid targetId"));
                return;
            }

            int conversationId = -1;
            if ("PRIVATE".equals(type)) {
                conversationId = conversationDAO.getOrCreatePrivateConversationId(currentUser.getId(), targetId);
            } else if ("GROUP".equals(type)) {
                conversationId = conversationDAO.getOrCreateGroupConversationId(targetId);
            }

            if (conversationId != -1) {
                // Get last 50 messages
                List<Message> messages = messageDAO.getMessages(conversationId, 50, 0);
                // The DAO returns DESC order (newest first), but UI usually wants ASC (oldest first) to append to bottom
                // So reverse the list
                Collections.reverse(messages);
                ResponseUtil.writeJson(resp, ApiResponse.success(messages));
            } else {
                ResponseUtil.writeJson(resp, ApiResponse.success(Collections.emptyList()));
            }
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
