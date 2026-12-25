package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.ConceptRequest;
import com.wxu.edurecsys.dto.ConceptResponse;
import com.wxu.edurecsys.entity.Concept;
import com.wxu.edurecsys.repository.ConceptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConceptService {

    private final ConceptRepository repo;

    public List<ConceptResponse> list() {
        return repo.findAll().stream().map(this::toResp).toList();
    }

    public ConceptResponse get(Long id) {
        return toResp(find(id));
    }

    public ConceptResponse create(ConceptRequest req) {
        Concept c = new Concept();
        c.setName(req.getName());
        c.setSubject(req.getSubject());
        return toResp(repo.save(c));
    }

    public ConceptResponse update(Long id, ConceptRequest req) {
        Concept c = find(id);
        c.setName(req.getName());
        c.setSubject(req.getSubject());
        return toResp(repo.save(c));
    }

    public void delete(Long id) {
        find(id);
        repo.deleteById(id);
    }

    private Concept find(Long id) {
        return repo.findById(id).orElseThrow(() -> new BusinessException(404, "知识点不存在"));
    }

    private ConceptResponse toResp(Concept c) {
        ConceptResponse r = new ConceptResponse();
        r.setId(c.getId());
        r.setName(c.getName());
        r.setSubject(c.getSubject());
        return r;
    }
}
