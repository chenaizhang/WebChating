package com.webchat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webchat.dao.UserDAO;
import com.webchat.model.ApiResponse;
import com.webchat.model.User;
import com.webchat.util.ResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@WebServlet("/api/user/*")
public class UserServlet extends HttpServlet {
    private final UserDAO userDAO = new UserDAO();
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        
        if ("/search".equals(pathInfo)) {
            String idParam = req.getParameter("id");
            if (idParam != null) {
                try {
                    int id = Integer.parseInt(idParam);
                    Optional<User> user = userDAO.findById(id);
                    if (user.isPresent()) {
                        // Don't leak password hash
                        User foundUser = user.get();
                        foundUser.setPasswordHash(null);
                        ResponseUtil.writeJson(resp, ApiResponse.success(foundUser));
                    } else {
                        ResponseUtil.writeJson(resp, ApiResponse.error(404, "User not found"));
                    }
                } catch (NumberFormatException e) {
                    ResponseUtil.writeJson(resp, ApiResponse.error(400, "Invalid ID format"));
                }
            } else {
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Missing ID parameter"));
            }
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User currentUser = (User) req.getSession().getAttribute("user");
        if (currentUser == null) {
            ResponseUtil.writeJson(resp, ApiResponse.error(401, "Unauthorized"));
            return;
        }

        String pathInfo = req.getPathInfo();
        if ("/update".equals(pathInfo)) {
            // Read input stream once
            String jsonBody = new String(req.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            System.out.println("Received Update Profile JSON: " + jsonBody);

            Map<String, String> body;
            try {
                body = mapper.readValue(jsonBody, Map.class);
            } catch (Exception e) {
                e.printStackTrace();
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Invalid JSON format"));
                return;
            }

            String nickname = body.get("nickname");
            String gender = body.get("gender");
            String avatarUrl = body.get("avatarUrl");

            if (nickname != null) currentUser.setNickname(nickname);
            if (gender != null) currentUser.setGender(gender);
            if (avatarUrl != null) currentUser.setAvatarUrl(avatarUrl);

            System.out.println("Updating user " + currentUser.getId() + " to: " + currentUser.getNickname() + ", " + currentUser.getGender());

            if (userDAO.updateUser(currentUser)) {
                // Update session
                req.getSession().setAttribute("user", currentUser);
                ResponseUtil.writeJson(resp, ApiResponse.success(currentUser));
            } else {
                ResponseUtil.writeJson(resp, ApiResponse.error(500, "Failed to update profile"));
            }
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
