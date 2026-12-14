package com.app.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** An employee record. "designation" is stored in the employees.role column. */
public class Employee {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern CONTACT = Pattern.compile("^\\+?[0-9][0-9 \\-]{6,19}$");

    public int id;
    public String name = "";
    public String email = "";
    public String contact = "";
    public Integer age;
    public String designation = "";
    /** Username of the linked login account, if any (read-only, from a join). */
    public String username;

    /** Field-level checks. Uniqueness of email is checked by the caller. */
    public Map<String, String> validate() {
        Map<String, String> errors = new LinkedHashMap<>();
        if (name.isEmpty()) {
            errors.put("name", "Name is required.");
        } else if (name.length() > 100) {
            errors.put("name", "Name must be 100 characters or fewer.");
        }
        validateContactDetails(errors);
        if (age == null) {
            errors.put("age", "Age must be a number.");
        } else if (age < 18 || age > 100) {
            errors.put("age", "Age must be between 18 and 100.");
        }
        if (designation.isEmpty()) {
            errors.put("designation", "Designation is required.");
        } else if (designation.length() > 100) {
            errors.put("designation", "Designation must be 100 characters or fewer.");
        }
        return errors;
    }

    /** Checks only the fields an employee may edit on their own profile. */
    public void validateContactDetails(Map<String, String> errors) {
        if (email.isEmpty()) {
            errors.put("email", "Email is required.");
        } else if (email.length() > 150 || !EMAIL.matcher(email).matches()) {
            errors.put("email", "Enter a valid email address.");
        }
        if (contact.isEmpty()) {
            errors.put("contact", "Contact number is required.");
        } else if (!CONTACT.matcher(contact).matches()) {
            errors.put("contact", "Use 7–20 digits; spaces, dashes and a leading + are allowed.");
        }
    }
}
