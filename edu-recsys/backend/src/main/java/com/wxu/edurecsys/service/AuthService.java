package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.LoginRequest;
import com.wxu.edurecsys.dto.LoginResponse;
import com.wxu.edurecsys.dto.RegisterRequest;
import com.wxu.edurecsys.entity.Student;
import com.wxu.edurecsys.repository.StudentRepository;
import com.wxu.edurecsys.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginResponse register(RegisterRequest req) {
        if (studentRepository.existsByUsername(req.getUsername())) {
            throw new BusinessException("用户名已存在");
        }
        Student s = new Student();
        s.setUsername(req.getUsername());
        s.setPassword(passwordEncoder.encode(req.getPassword()));
        s.setRealName(req.getRealName());
        s.setMajor(req.getMajor());
        s.setGrade(req.getGrade());
        s.setInterestTags(req.getInterestTags());
        s.setRole("STUDENT");
        s.setStatus(1);
        s.setCreatedAt(LocalDateTime.now());
        studentRepository.save(s);
        return toResponse(s);
    }

    public LoginResponse login(LoginRequest req) {
        Student s = studentRepository.findByUsername(req.getUsername())
                .orElseThrow(() -> new BusinessException(401, "用户名或密码错误"));
        if (!passwordEncoder.matches(req.getPassword(), s.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (s.getStatus() == null || s.getStatus() != 1) {
            throw new BusinessException(403, "账号已禁用");
        }
        return toResponse(s);
    }

    private LoginResponse toResponse(Student s) {
        String token = jwtService.generate(s.getId(), s.getUsername(), s.getRole());
        return LoginResponse.builder()
                .token(token)
                .studentId(s.getId())
                .username(s.getUsername())
                .realName(s.getRealName())
                .role(s.getRole())
                .major(s.getMajor())
                .grade(s.getGrade())
                .build();
    }
}
