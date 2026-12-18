package com.bhc.bootfeet.service;

import com.bhc.bootfeet.repository.UserRepository;
import java.util.Locale;

public final class UserIds {
    private UserIds() {}
    public static String allocate(UserRepository users, String name, String number) {
        String first = name.trim().split("\\s+")[0].toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        String base = (first.isBlank() ? "student" : first.substring(0, Math.min(40, first.length()))) + "_2027";
        if (!users.existsByUsernameIgnoreCase(base)) return base;
        String digits = number == null ? "" : number.replaceAll("[^0-9]", "");
        String suffix = digits.substring(Math.max(0, digits.length()-3));
        String candidate = base + suffix;
        int i=2;
        while (users.existsByUsernameIgnoreCase(candidate)) candidate = base + suffix + "_" + i++;
        return candidate;
    }
}
