package com.agri.farm.controller;

import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.farm.entity.Batch;
import com.agri.farm.entity.Farm;
import com.agri.farm.mapper.BatchMapper;
import com.agri.farm.mapper.FarmMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class FarmController {

    @Autowired
    private FarmMapper farmMapper;

    @Autowired
    private BatchMapper batchMapper;

    @GetMapping("/farms")
    public R<List<Farm>> list(@RequestParam(value = "userId", required = false) Long userId) {
        LambdaQueryWrapper<Farm> wrapper = new LambdaQueryWrapper<Farm>()
                .eq(userId != null, Farm::getUserId, userId)
                .orderByAsc(Farm::getId);
        return R.ok(farmMapper.selectList(wrapper));
    }

    @GetMapping("/farms/{id}")
    public R<Farm> get(@PathVariable("id") Long id) {
        Farm farm = farmMapper.selectById(id);
        if (farm == null) {
            throw new BizException("地块不存在");
        }
        return R.ok(farm);
    }

    @PostMapping("/farms")
    public R<Farm> save(@RequestBody Farm farm) {
        if (farm.getName() == null || farm.getUserId() == null) {
            throw new BizException("地块名称与所属农户不能为空");
        }
        farm.setId(null);
        farmMapper.insert(farm);
        return R.ok(farm);
    }

    @GetMapping("/farms/{farmId}/batches")
    public R<List<Batch>> batches(@PathVariable("farmId") Long farmId) {
        return R.ok(batchMapper.selectList(new LambdaQueryWrapper<Batch>()
                .eq(Batch::getFarmId, farmId)
                .orderByDesc(Batch::getId)));
    }

    @GetMapping("/batches/{id}")
    public R<Batch> batch(@PathVariable("id") Long id) {
        Batch batch = batchMapper.selectById(id);
        if (batch == null) {
            throw new BizException("种植批次不存在");
        }
        return R.ok(batch);
    }

    @PostMapping("/batches")
    public R<Batch> saveBatch(@RequestBody Batch batch) {
        if (batch.getFarmId() == null || batch.getCropName() == null) {
            throw new BizException("地块与作物名称不能为空");
        }
        batch.setId(null);
        if (batch.getStatus() == null) {
            batch.setStatus(1);
        }
        batchMapper.insert(batch);
        return R.ok(batch);
    }
}
