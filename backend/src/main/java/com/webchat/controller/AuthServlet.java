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
import jakarta.servlet.http.HttpSession;
import at.favre.lib.crypto.bcrypt.BCrypt;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@WebServlet("/api/auth/*")
public class AuthServlet extends HttpServlet {
    private final UserDAO userDAO = new UserDAO();
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        
        if ("/register".equals(pathInfo)) {
            handleRegister(req, resp);
        } else if ("/login".equals(pathInfo)) {
            handleLogin(req, resp);
        } else if ("/logout".equals(pathInfo)) {
            handleLogout(req, resp);
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> body = mapper.readValue(req.getInputStream(), Map.class);
        String username = body.get("username");
        String password = body.get("password");
        String nickname = body.get("nickname");

        if (username == null || password == null || nickname == null) {
            ResponseUtil.writeJson(resp, ApiResponse.error(400, "Missing fields"));
            return;
        }

        if (userDAO.findByUsername(username).isPresent()) {
            ResponseUtil.writeJson(resp, ApiResponse.error(409, "Username already exists"));
            return;
        }

        String passwordHash = BCrypt.withDefaults().hashToString(12, password.toCharArray());
        User user = new User(username, passwordHash, nickname);
        
        if (userDAO.createUser(user)) {
            ResponseUtil.writeJson(resp, ApiResponse.success(null));
        } else {
            ResponseUtil.writeJson(resp, ApiResponse.error(500, "Database error"));
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, String> body = mapper.readValue(req.getInputStream(), Map.class);
        String username = body.get("username");
        String password = body.get("password");

        Optional<User> userOpt = userDAO.findByUsername(username);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            BCrypt.Result result = BCrypt.verifyer().verify(password.toCharArray(), user.getPasswordHash());
            if (result.verified) {
                HttpSession session = req.getSession();
                session.setAttribute("user", user);
                user.setPasswordHash(null); // Don't send hash back
                ResponseUtil.writeJson(resp, ApiResponse.success(user));
                return;
            } else {
                ResponseUtil.writeJson(resp, ApiResponse.error(1002, "Password incorrect"));
                return;
            }
        }
        
        ResponseUtil.writeJson(resp, ApiResponse.error(1001, "Account does not exist"));
    }

    private void handleLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.getSession().invalidate();
        ResponseUtil.writeJson(resp, ApiResponse.success(null));
    }
}
