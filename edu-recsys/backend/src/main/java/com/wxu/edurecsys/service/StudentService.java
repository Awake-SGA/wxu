package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.StudentResponse;
import com.wxu.edurecsys.dto.UpdateProfileRequest;
import com.wxu.edurecsys.entity.Student;
import com.wxu.edurecsys.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository repo;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    public StudentResponse get(Long id) {
        return toResp(find(id));
    }

    public StudentResponse me(Long studentId) {
        return toResp(find(studentId));
    }

    public StudentResponse updateProfile(Long studentId, UpdateProfileRequest req) {
        Student s = find(studentId);
        if (req.getRealName() != null) s.setRealName(req.getRealName());
        if (req.getMajor() != null) s.setMajor(req.getMajor());
        if (req.getGrade() != null) s.setGrade(req.getGrade());
        if (req.getInterestTags() != null) s.setInterestTags(req.getInterestTags());
        return toResp(repo.save(s));
    }

    public void changePassword(Long studentId, String oldPassword, String newPassword) {
        Student s = find(studentId);
        if (s.getPassword() == null || !passwordEncoder.matches(oldPassword, s.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        s.setPassword(passwordEncoder.encode(newPassword));
        repo.save(s);
    }

    public List<StudentResponse> listAll() {
        return repo.findAll().stream().map(this::toResp).toList();
    }

    private Student find(Long id) {
        return repo.findById(id).orElseThrow(() -> new BusinessException(404, "学生不存在"));
    }

    private StudentResponse toResp(Student s) {
        StudentResponse r = new StudentResponse();
        r.setId(s.getId());
        r.setUsername(s.getUsername());
        r.setRealName(s.getRealName());
        r.setMajor(s.getMajor());
        r.setGrade(s.getGrade());
        r.setInterestTags(s.getInterestTags());
        r.setRole(s.getRole());
        r.setStatus(s.getStatus());
        r.setCreatedAt(s.getCreatedAt());
        return r;
    }
}
