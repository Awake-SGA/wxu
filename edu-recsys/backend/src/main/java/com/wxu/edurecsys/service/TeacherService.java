package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.TeacherRequest;
import com.wxu.edurecsys.dto.TeacherResponse;
import com.wxu.edurecsys.entity.Teacher;
import com.wxu.edurecsys.repository.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TeacherService {

    private final TeacherRepository repo;

    public List<TeacherResponse> list() {
        return repo.findAll().stream().map(this::toResp).toList();
    }

    public TeacherResponse get(Long id) {
        return toResp(find(id));
    }

    public TeacherResponse create(TeacherRequest req) {
        Teacher t = new Teacher();
        t.setName(req.getName());
        t.setOrgName(req.getOrgName());
        return toResp(repo.save(t));
    }

    public TeacherResponse update(Long id, TeacherRequest req) {
        Teacher t = find(id);
        t.setName(req.getName());
        t.setOrgName(req.getOrgName());
        return toResp(repo.save(t));
    }

    public void delete(Long id) {
        find(id);
        repo.deleteById(id);
    }

    private Teacher find(Long id) {
        return repo.findById(id).orElseThrow(() -> new BusinessException(404, "教师不存在"));
    }

    private TeacherResponse toResp(Teacher t) {
        TeacherResponse r = new TeacherResponse();
        r.setId(t.getId());
        r.setName(t.getName());
        r.setOrgName(t.getOrgName());
        return r;
    }
}
