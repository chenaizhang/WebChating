package com.webchat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webchat.dao.GroupDAO;
import com.webchat.model.ApiResponse;
import com.webchat.model.Group;
import com.webchat.model.User;
import com.webchat.util.ResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

@WebServlet("/api/group/*")
public class GroupServlet extends HttpServlet {
    private final GroupDAO groupDAO = new GroupDAO();
    private final ObjectMapper mapper = new ObjectMapper();

    // DTO for create group request
    private static class CreateGroupRequest {
        public String name;
        public String description;
        public List<Integer> initialMemberIds;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User currentUser = (User) req.getSession().getAttribute("user");
        if (currentUser == null) {
            ResponseUtil.writeJson(resp, ApiResponse.error(401, "Unauthorized"));
            return;
        }

        String pathInfo = req.getPathInfo();
        if ("/list".equals(pathInfo)) {
            List<Group> groups = groupDAO.getUserGroups(currentUser.getId());
            ResponseUtil.writeJson(resp, ApiResponse.success(groups));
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
        if ("/create".equals(pathInfo)) {
            // Read input stream once
            String jsonBody = new String(req.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            System.out.println("Received Create Group JSON: " + jsonBody);

            CreateGroupRequest reqBody;
            try {
                reqBody = mapper.readValue(jsonBody, CreateGroupRequest.class);
            } catch (Exception e) {
                e.printStackTrace();
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Invalid JSON format"));
                return;
            }
            
            String name = reqBody.name;
            String description = reqBody.description;
            List<Integer> initialMemberIds = reqBody.initialMemberIds;

            System.out.println("Parsed - Name: " + name + ", Desc: " + description + ", Members: " + initialMemberIds);

            if (name == null || name.isEmpty()) {
                ResponseUtil.writeJson(resp, ApiResponse.error(400, "Group name is required"));
                return;
            }

            if (initialMemberIds == null) {
                initialMemberIds = new ArrayList<>();
            }
            
            System.out.println("Member count: " + initialMemberIds.size());
            
            if (initialMemberIds.size() < 2) {
                 System.out.println("Validation failed: Not enough members");
                 ResponseUtil.writeJson(resp, ApiResponse.error(400, "Group must have at least 3 members (including you)"));
                 return;
            }

            Group group = new Group();
            group.setOwnerId(currentUser.getId());
            group.setName(name);
            group.setDescription(description);

            int groupId = groupDAO.createGroup(group);
            if (groupId > 0) {
                // Add invited members
                for (Integer memberId : initialMemberIds) {
                    groupDAO.addGroupMember(groupId, memberId, "MEMBER");
                }
                ResponseUtil.writeJson(resp, ApiResponse.success(group));
            } else {
                ResponseUtil.writeJson(resp, ApiResponse.error(500, "Failed to create group"));
            }
        } else if ("/join".equals(pathInfo)) {
             Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);
             Object groupIdObj = body.get("groupId");
             
             if (groupIdObj == null) {
                 ResponseUtil.writeJson(resp, ApiResponse.error(400, "Missing groupId"));
                 return;
             }
             int groupId = Integer.parseInt(groupIdObj.toString());
             
             if (groupDAO.addGroupMember(groupId, currentUser.getId(), "MEMBER")) {
                 ResponseUtil.writeJson(resp, ApiResponse.success(null));
             } else {
                 ResponseUtil.writeJson(resp, ApiResponse.error(500, "Failed to join group"));
             }
        } else {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
