package com.agri.user.controller;

import com.agri.common.result.R;
import com.agri.user.entity.FarmTask;
import com.agri.user.mapper.FarmTaskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 农事处置任务：接收 agri-stress 处方下发与 agri-env-forecast 调控预案下发
 */
@RestController
@RequestMapping("/users/tasks")
public class FarmTaskController {

    @Autowired
    private FarmTaskMapper farmTaskMapper;

    @PostMapping
    public R<FarmTask> create(@RequestBody FarmTask task) {
        if (task.getTitle() == null) {
            return R.fail("任务标题不能为空");
        }
        task.setId(null);
        if (task.getStatus() == null) {
            task.setStatus(0);
        }
        if (task.getCreateTime() == null) {
            task.setCreateTime(LocalDateTime.now());
        }
        farmTaskMapper.insert(task);
        return R.ok(task);
    }

    @GetMapping
    public R<List<FarmTask>> list(@RequestParam(value = "userId", required = false) Long userId,
                                  @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(farmTaskMapper.selectList(new LambdaQueryWrapper<FarmTask>()
                .eq(userId != null, FarmTask::getUserId, userId)
                .eq(status != null, FarmTask::getStatus, status)
                .orderByDesc(FarmTask::getId)
                .last("limit 100")));
    }

    @PostMapping("/{id}/finish")
    public R<FarmTask> finish(@PathVariable("id") Long id) {
        FarmTask task = farmTaskMapper.selectById(id);
        if (task == null) {
            return R.fail("任务不存在");
        }
        task.setStatus(1);
        task.setFinishTime(LocalDateTime.now());
        farmTaskMapper.updateById(task);
        return R.ok(task);
    }
}
