package com.webchat.util;

import at.favre.lib.crypto.bcrypt.BCrypt;

public class BCryptTool {
    public static void main(String[] args) {
        String password = "11111111";
        String hash = BCrypt.withDefaults().hashToString(12, password.toCharArray());
        System.out.println(hash);
    }
}
