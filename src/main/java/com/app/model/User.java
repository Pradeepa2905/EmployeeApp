package com.app.model;

import java.sql.Timestamp;

/** A login account. May be linked to one employee record. */
public class User {
    public int id;
    public String username = "";
    public String passwordHash;
    public Role role = Role.EMPLOYEE;
    public Integer employeeId;
    public String employeeName;
    public boolean active = true;
    public Timestamp lastLogin;

    public boolean hasRole(Role... roles) {
        for (Role r : roles) {
            if (role == r) {
                return true;
            }
        }
        return false;
    }
}
