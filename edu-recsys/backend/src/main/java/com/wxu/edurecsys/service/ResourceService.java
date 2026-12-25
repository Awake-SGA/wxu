package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.*;
import com.wxu.edurecsys.entity.*;
import com.wxu.edurecsys.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ResourceService {

    private final ResourceRepository resourceRepo;
    private final TeacherRepository teacherRepo;
    private final ConceptRepository conceptRepo;
    private final ResourceConceptRepository resourceConceptRepo;
    private final ResourcePrerequisiteRepository prerequisiteRepo;

    public PageResult<ResourceResponse> search(String keyword, String type, String subject,
                                               Integer status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id"));
        String kw = blankToNull(keyword);
        String ty = blankToNull(type);
        String sub = blankToNull(subject);
        Page<Resource> p = resourceRepo.search(kw, ty, sub, status, pageable);
        return PageResult.<ResourceResponse>builder()
                .list(p.getContent().stream().map(this::toResp).toList())
                .total(p.getTotalElements())
                .page(page)
                .size(size)
                .build();
    }

    @Transactional(readOnly = true)
    public ResourceResponse get(Long id) {
        return toResp(find(id));
    }

    @Transactional
    public ResourceResponse create(ResourceRequest req) {
        Resource r = new Resource();
        apply(r, req);
        r.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        r.setCreatedAt(LocalDateTime.now());
        return toResp(resourceRepo.save(r));
    }

    @Transactional
    public ResourceResponse update(Long id, ResourceRequest req) {
        Resource r = find(id);
        apply(r, req);
        if (req.getStatus() != null) r.setStatus(req.getStatus());
        return toResp(resourceRepo.save(r));
    }

    @Transactional
    public void delete(Long id) {
        find(id);
        resourceRepo.deleteById(id);
    }

    // ---------- 知识点关联 ----------

    public List<ResourceConceptResponse> listConcepts(Long resourceId) {
        find(resourceId);
        List<ResourceConcept> rcs = resourceConceptRepo.findByResourceId(resourceId);
        Map<Long, Concept> conceptMap = conceptRepo.findAllById(rcs.stream().map(ResourceConcept::getConceptId).toList())
                .stream().collect(Collectors.toMap(Concept::getId, c -> c));
        return rcs.stream().map(rc -> {
            ResourceConceptResponse resp = new ResourceConceptResponse();
            resp.setConceptId(rc.getConceptId());
            Concept c = conceptMap.get(rc.getConceptId());
            if (c != null) {
                resp.setConceptName(c.getName());
                resp.setSubject(c.getSubject());
            }
            resp.setWeight(rc.getWeight());
            return resp;
        }).toList();
    }

    @Transactional
    public void assignConcepts(Long resourceId, ResourceConceptAssignment req) {
        find(resourceId);
        resourceConceptRepo.deleteByResourceId(resourceId);
        for (var item : req.getItems()) {
            if (!conceptRepo.existsById(item.getConceptId())) {
                throw new BusinessException(404, "知识点不存在: " + item.getConceptId());
            }
            ResourceConcept rc = new ResourceConcept(resourceId, item.getConceptId(),
                    item.getWeight() == null ? 1.0 : item.getWeight());
            resourceConceptRepo.save(rc);
        }
    }

    // ---------- 先修关系 ----------

    public List<PrerequisiteResponse> listPrerequisites(Long resourceId) {
        find(resourceId);
        List<ResourcePrerequisite> prs = prerequisiteRepo.findByResourceId(resourceId);
        Map<Long, Resource> resMap = resourceRepo.findAllById(prs.stream().map(ResourcePrerequisite::getPrerequisiteId).toList())
                .stream().collect(Collectors.toMap(Resource::getId, r -> r));
        return prs.stream().map(pr -> {
            PrerequisiteResponse resp = new PrerequisiteResponse();
            resp.setPrerequisiteId(pr.getPrerequisiteId());
            Resource pre = resMap.get(pr.getPrerequisiteId());
            if (pre != null) resp.setPrerequisiteTitle(pre.getTitle());
            resp.setConfidence(pr.getConfidence());
            return resp;
        }).toList();
    }

    @Transactional
    public void assignPrerequisites(Long resourceId, PrerequisiteRequest req) {
        find(resourceId);
        prerequisiteRepo.deleteByResourceId(resourceId);
        for (var item : req.getItems()) {
            if (item.getPrerequisiteId().equals(resourceId)) {
                throw new BusinessException("资源不能作为自身的前置");
            }
            if (!resourceRepo.existsById(item.getPrerequisiteId())) {
                throw new BusinessException(404, "先修资源不存在: " + item.getPrerequisiteId());
            }
            ResourcePrerequisite pr = new ResourcePrerequisite(resourceId, item.getPrerequisiteId(),
                    item.getConfidence() == null ? 1.0 : item.getConfidence());
            prerequisiteRepo.save(pr);
        }
    }

    private Resource find(Long id) {
        return resourceRepo.findById(id).orElseThrow(() -> new BusinessException(404, "资源不存在"));
    }

    private void apply(Resource r, ResourceRequest req) {
        r.setTitle(req.getTitle());
        r.setType(req.getType());
        r.setSubject(req.getSubject());
        r.setDifficulty(req.getDifficulty());
        r.setMinGrade(req.getMinGrade());
        r.setCoverUrl(req.getCoverUrl());
        r.setUrl(req.getUrl());
        r.setDescription(req.getDescription());
        if (req.getTeacherId() != null) {
            Teacher t = teacherRepo.findById(req.getTeacherId())
                    .orElseThrow(() -> new BusinessException(404, "教师不存在"));
            r.setTeacher(t);
        } else {
            r.setTeacher(null);
        }
    }

    private ResourceResponse toResp(Resource r) {
        ResourceResponse resp = new ResourceResponse();
        resp.setId(r.getId());
        resp.setTitle(r.getTitle());
        resp.setType(r.getType());
        resp.setSubject(r.getSubject());
        resp.setDifficulty(r.getDifficulty());
        resp.setMinGrade(r.getMinGrade());
        resp.setCoverUrl(r.getCoverUrl());
        resp.setUrl(r.getUrl());
        resp.setDescription(r.getDescription());
        if (r.getTeacher() != null) {
            resp.setTeacherId(r.getTeacher().getId());
            resp.setTeacherName(r.getTeacher().getName());
        }
        resp.setStatus(r.getStatus());
        resp.setCreatedAt(r.getCreatedAt());
        return resp;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
