package com.wxu.edurecsys.service;

import com.wxu.edurecsys.common.BusinessException;
import com.wxu.edurecsys.dto.BehaviorRequest;
import com.wxu.edurecsys.dto.BehaviorResponse;
import com.wxu.edurecsys.dto.MyResourceItem;
import com.wxu.edurecsys.entity.Behavior;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.Teacher;
import com.wxu.edurecsys.repository.BehaviorRepository;
import com.wxu.edurecsys.repository.ResourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BehaviorService {

    private static final Set<String> ALLOWED_ACTIONS = Set.of("ENROLL", "PLAY", "ANSWER", "FAVORITE");

    private final BehaviorRepository repo;
    private final ResourceRepository resourceRepo;

    public BehaviorResponse record(Long studentId, BehaviorRequest req) {
        String action = req.getAction().toUpperCase();
        if (!ALLOWED_ACTIONS.contains(action)) {
            throw new BusinessException("不支持的行为类型: " + req.getAction());
        }
        if (!resourceRepo.existsById(req.getResourceId())) {
            throw new BusinessException(404, "资源不存在");
        }
        // ENROLL/FAVORITE 为幂等状态型行为：已存在则直接返回（幂等成功）；
        // 其余行为（PLAY/ANSWER）也依赖唯一索引，重复请求视为幂等返回原记录
        List<Behavior> existing = repo.findByStudentIdAndResourceIdAndAction(studentId, req.getResourceId(), action);
        if (!existing.isEmpty()) {
            return toResp(existing.get(0));
        }
        Behavior b = new Behavior();
        b.setStudentId(studentId);
        b.setResourceId(req.getResourceId());
        b.setAction(action);
        b.setValue(req.getValue() == null ? 1.0 : req.getValue());
        b.setCreatedAt(LocalDateTime.now());
        try {
            repo.saveAndFlush(b);
        } catch (org.springframework.dao.DataIntegrityViolationException dup) {
            // 并发请求下唯一约束兜底：回读已存在记录作为幂等成功返回
            List<Behavior> again = repo.findByStudentIdAndResourceIdAndAction(studentId, req.getResourceId(), action);
            if (!again.isEmpty()) {
                return toResp(again.get(0));
            }
            throw dup;
        }
        return toResp(b);
    }

    @Transactional(readOnly = true)
    public List<BehaviorResponse> listMine(Long studentId) {
        List<Behavior> behaviors = repo.findByStudentIdOrderByCreatedAtDesc(studentId);
        if (behaviors.isEmpty()) {
            return List.of();
        }
        Set<Long> resourceIds = new HashSet<>();
        for (Behavior b : behaviors) {
            resourceIds.add(b.getResourceId());
        }
        Map<Long, Resource> resourceMap = new HashMap<>();
        for (Resource r : resourceRepo.findAllById(resourceIds)) {
            resourceMap.put(r.getId(), r);
        }
        List<BehaviorResponse> out = new ArrayList<>(behaviors.size());
        for (Behavior b : behaviors) {
            BehaviorResponse r = toResp(b);
            Resource res = resourceMap.get(b.getResourceId());
            if (res != null) {
                r.setResourceTitle(res.getTitle());
                r.setResourceType(res.getType());
                r.setResourceSubject(res.getSubject());
            }
            out.add(r);
        }
        return out;
    }

    /** 我的某类行为资源（如 ENROLL 已选、FAVORITE 收藏） */
    @Transactional(readOnly = true)
    public List<MyResourceItem> listMineByAction(Long studentId, String action) {
        List<Behavior> behaviors = repo.findByStudentIdAndActionOrderByCreatedAtDesc(studentId, action.toUpperCase());
        if (behaviors.isEmpty()) {
            return List.of();
        }
        Set<Long> resourceIds = new HashSet<>();
        for (Behavior b : behaviors) {
            resourceIds.add(b.getResourceId());
        }
        Map<Long, Resource> resourceMap = new HashMap<>();
        for (Resource r : resourceRepo.findAllById(resourceIds)) {
            resourceMap.put(r.getId(), r);
        }
        List<MyResourceItem> items = new ArrayList<>();
        for (Behavior b : behaviors) {
            Resource r = resourceMap.get(b.getResourceId());
            MyResourceItem item = new MyResourceItem();
            item.setResourceId(b.getResourceId());
            item.setAction(b.getAction());
            item.setValue(b.getValue());
            item.setTime(b.getCreatedAt());
            if (r != null) {
                item.setTitle(r.getTitle());
                item.setType(r.getType());
                item.setSubject(r.getSubject());
                Teacher t = r.getTeacher();
                if (t != null) {
                    item.setTeacherName(t.getName());
                }
            }
            items.add(item);
        }
        return items;
    }

    /** 取消行为（取消选课 / 取消收藏） */
    @Transactional
    public void cancel(Long studentId, Long resourceId, String action) {
        repo.deleteByStudentIdAndResourceIdAndAction(studentId, resourceId, action.toUpperCase());
    }

    private BehaviorResponse toResp(Behavior b) {
        BehaviorResponse r = new BehaviorResponse();
        r.setId(b.getId());
        r.setStudentId(b.getStudentId());
        r.setResourceId(b.getResourceId());
        r.setAction(b.getAction());
        r.setValue(b.getValue());
        r.setCreatedAt(b.getCreatedAt());
        return r;
    }
}
