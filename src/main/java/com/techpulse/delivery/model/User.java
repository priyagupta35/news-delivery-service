package com.techpulse.delivery.model;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(
    name = "users",
    indexes = {
        @Index(name = "idx_users_email", columnList = "email", unique = true)
    }
)
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    // Plain String — no enum, no @Enumerated
    @Column(name = "role", nullable = false)
      private String role;
    public User() {}

    public User(String username, String email,
                String password, String role) {
        this.username = username;
        this.email = email;
        this.password = password;
        this.role = role;
    }
  
  
    @JsonIgnore
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // role is a plain String like "ADMIN" or "CONTRIBUTOR"
        // SimpleGrantedAuthority needs "ROLE_ADMIN" format
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
    
    @JsonIgnore
    @Override
    public String getPassword() { return password; }

    // Spring Security uses getUsername() as the login identifier
    // We return email because users log in with their email
    @Override
    public String getUsername() { return email; }
@JsonIgnore
    @Override
    public boolean isAccountNonExpired() { return true; }
@JsonIgnore
    @Override
    public boolean isAccountNonLocked() { return true; }
@JsonIgnore
    @Override
    public boolean isCredentialsNonExpired() { return true; }
@JsonIgnore
    @Override
    public boolean isEnabled() { return true; }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}