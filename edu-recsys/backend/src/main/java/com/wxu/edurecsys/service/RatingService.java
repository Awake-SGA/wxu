package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.RatingRequest;
import com.wxu.edurecsys.dto.RatingResponse;
import com.wxu.edurecsys.entity.Rating;
import com.wxu.edurecsys.entity.RatingId;
import com.wxu.edurecsys.repository.RatingRepository;
import com.wxu.edurecsys.repository.ResourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RatingService {

    private final RatingRepository repo;
    private final ResourceRepository resourceRepo;

    public RatingResponse rate(Long studentId, RatingRequest req) {
        if (!resourceRepo.existsById(req.getResourceId())) {
            throw new BusinessException(404, "资源不存在");
        }
        // upsert：同一学生对同一资源只保留一条评分，已评分可修改
        Rating r = repo.findById(new RatingId(studentId, req.getResourceId())).orElseGet(Rating::new);
        r.setStudentId(studentId);
        r.setResourceId(req.getResourceId());
        r.setScore(req.getScore());
        r.setRefreshedAt(LocalDateTime.now());
        repo.save(r);
        return toResp(r);
    }

    public List<RatingResponse> listMine(Long studentId) {
        return repo.findByStudentIdOrderByRefreshedAtDesc(studentId).stream().map(this::toResp).toList();
    }

    private RatingResponse toResp(Rating r) {
        RatingResponse resp = new RatingResponse();
        resp.setStudentId(r.getStudentId());
        resp.setResourceId(r.getResourceId());
        resp.setScore(r.getScore());
        resp.setRefreshedAt(r.getRefreshedAt());
        resp.setRatedAt(r.getRefreshedAt());
        return resp;
    }
}
