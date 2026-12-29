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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
public class FarmController {

    @Autowired
    private FarmMapper farmMapper;

    @Autowired
    private BatchMapper batchMapper;

    /* ---------------- 地块 ---------------- */

    @GetMapping("/farms")
    public R<List<Farm>> list(@RequestParam(value = "userId", required = false) Long userId,
                              @RequestParam(value = "keyword", required = false) String keyword,
                              @RequestParam(value = "farmType", required = false) Integer farmType) {
        String kw = keyword == null ? null : keyword.trim();
        LambdaQueryWrapper<Farm> wrapper = new LambdaQueryWrapper<Farm>()
                .eq(userId != null, Farm::getUserId, userId)
                .eq(farmType != null, Farm::getFarmType, farmType)
                .and(kw != null && !kw.isEmpty(), w -> w.like(Farm::getName, kw)
                        .or().like(Farm::getCropType, kw)
                        .or().like(Farm::getAddress, kw))
                .orderByAsc(Farm::getId);
        return R.ok(farmMapper.selectList(wrapper));
    }

    @GetMapping("/farms/stats/overview")
    public R<Map<String, Object>> statsOverview(@RequestParam(value = "userId", required = false) Long userId) {
        List<Farm> farms = farmMapper.selectList(new LambdaQueryWrapper<Farm>()
                .eq(userId != null, Farm::getUserId, userId)
                .orderByAsc(Farm::getId));
        List<Batch> batches = batchMapper.selectList(new LambdaQueryWrapper<Batch>().orderByDesc(Batch::getId));

        Map<Long, List<Batch>> byFarmId = batches.stream()
                .filter(b -> b.getFarmId() != null)
                .collect(Collectors.groupingBy(Batch::getFarmId));

        BigDecimal totalArea = farms.stream()
                .map(f -> f.getArea() == null ? BigDecimal.ZERO : f.getArea())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long growing = batches.stream().filter(b -> Integer.valueOf(1).equals(b.getStatus())).count();
        long harvested = batches.stream().filter(b -> Integer.valueOf(2).equals(b.getStatus())).count();
        Set<String> crops = farms.stream().map(Farm::getCropType).filter(c -> c != null && !c.isEmpty())
                .collect(Collectors.toSet());
        BigDecimal expectYield = batches.stream()
                .map(b -> b.getExpectYield() == null ? BigDecimal.ZERO : b.getExpectYield())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Map<String, Object>> farmStats = new ArrayList<>();
        for (Farm farm : farms) {
            List<Batch> list = byFarmId.getOrDefault(farm.getId(), new ArrayList<>());
            Map<String, BigDecimal> cropYield = new LinkedHashMap<>();
            Map<String, Integer> cropBatches = new LinkedHashMap<>();
            for (Batch b : list) {
                String crop = b.getCropName() == null ? "未标注" : b.getCropName();
                BigDecimal y = b.getExpectYield() == null ? BigDecimal.ZERO : b.getExpectYield();
                cropYield.merge(crop, y, BigDecimal::add);
                cropBatches.merge(crop, 1, Integer::sum);
            }
            List<Map<String, Object>> cropList = new ArrayList<>();
            cropYield.forEach((crop, y) -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("cropName", crop);
                item.put("batchCount", cropBatches.get(crop));
                item.put("expectYield", y);
                cropList.add(item);
            });
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("farmId", farm.getId());
            row.put("farmName", farm.getName());
            row.put("farmType", farm.getFarmType());
            row.put("cropType", farm.getCropType());
            row.put("area", farm.getArea() == null ? BigDecimal.ZERO : farm.getArea());
            row.put("batchCount", list.size());
            row.put("growingCount", list.stream().filter(b -> Integer.valueOf(1).equals(b.getStatus())).count());
            row.put("expectYield", cropYield.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
            row.put("crops", cropList);
            farmStats.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("farmCount", farms.size());
        data.put("totalArea", totalArea);
        data.put("avgArea", farms.isEmpty() ? BigDecimal.ZERO
                : totalArea.divide(BigDecimal.valueOf(farms.size()), 1, RoundingMode.HALF_UP));
        data.put("batchCount", batches.size());
        data.put("growingCount", growing);
        data.put("harvestedCount", harvested);
        data.put("cropCount", crops.size());
        data.put("expectYield", expectYield);
        data.put("byFarm", farmStats);
        return R.ok(data);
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
        if (farm.getFarmType() == null) {
            farm.setFarmType(1);
        }
        farmMapper.insert(farm);
        return R.ok(farm);
    }

    @PutMapping("/farms/{id}")
    public R<Farm> update(@PathVariable("id") Long id, @RequestBody Farm patch) {
        Farm exist = farmMapper.selectById(id);
        if (exist == null) {
            throw new BizException("地块不存在");
        }
        if (patch.getName() != null) {
            if (patch.getName().trim().isEmpty()) {
                throw new BizException("地块名称不能为空");
            }
            exist.setName(patch.getName().trim());
        }
        if (patch.getArea() != null) {
            exist.setArea(patch.getArea());
        }
        if (patch.getAddress() != null) {
            exist.setAddress(patch.getAddress());
        }
        if (patch.getCropType() != null) {
            exist.setCropType(patch.getCropType());
        }
        if (patch.getFarmType() != null) {
            exist.setFarmType(patch.getFarmType());
        }
        if (patch.getUserId() != null) {
            exist.setUserId(patch.getUserId());
        }
        farmMapper.updateById(exist);
        return R.ok(exist);
    }

    @DeleteMapping("/farms/{id}")
    public R<Map<String, Object>> delete(@PathVariable("id") Long id) {
        Farm exist = farmMapper.selectById(id);
        if (exist == null) {
            throw new BizException("地块不存在");
        }
        Number count = batchMapper.selectCount(new LambdaQueryWrapper<Batch>().eq(Batch::getFarmId, id));
        if (count != null && count.longValue() > 0) {
            throw new BizException("该地块下仍有 " + count.longValue() + " 个种植批次，请先删除批次");
        }
        farmMapper.deleteById(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("deleted", true);
        return R.ok(data);
    }

    /* ---------------- 种植批次 ---------------- */

    @GetMapping("/farms/{farmId}/batches")
    public R<List<Batch>> batches(@PathVariable("farmId") Long farmId) {
        return R.ok(batchMapper.selectList(new LambdaQueryWrapper<Batch>()
                .eq(Batch::getFarmId, farmId)
                .orderByDesc(Batch::getId)));
    }

    @GetMapping("/batches")
    public R<List<Batch>> listBatches(@RequestParam(value = "farmId", required = false) Long farmId,
                                      @RequestParam(value = "status", required = false) Integer status,
                                      @RequestParam(value = "keyword", required = false) String keyword) {
        String kw = keyword == null ? null : keyword.trim();
        LambdaQueryWrapper<Batch> wrapper = new LambdaQueryWrapper<Batch>()
                .eq(farmId != null, Batch::getFarmId, farmId)
                .eq(status != null, Batch::getStatus, status)
                .and(kw != null && !kw.isEmpty(), w -> w.like(Batch::getCropName, kw)
                        .or().like(Batch::getVariety, kw))
                .orderByDesc(Batch::getId);
        return R.ok(batchMapper.selectList(wrapper));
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
        if (farmMapper.selectById(batch.getFarmId()) == null) {
            throw new BizException("地块不存在");
        }
        batch.setId(null);
        if (batch.getStatus() == null) {
            batch.setStatus(1);
        }
        batchMapper.insert(batch);
        return R.ok(batch);
    }

    @PutMapping("/batches/{id}")
    public R<Batch> updateBatch(@PathVariable("id") Long id, @RequestBody Batch patch) {
        Batch exist = batchMapper.selectById(id);
        if (exist == null) {
            throw new BizException("种植批次不存在");
        }
        if (patch.getFarmId() != null) {
            if (farmMapper.selectById(patch.getFarmId()) == null) {
                throw new BizException("地块不存在");
            }
            exist.setFarmId(patch.getFarmId());
        }
        if (patch.getCropName() != null) {
            if (patch.getCropName().trim().isEmpty()) {
                throw new BizException("作物名称不能为空");
            }
            exist.setCropName(patch.getCropName().trim());
        }
        if (patch.getVariety() != null) {
            exist.setVariety(patch.getVariety());
        }
        if (patch.getPlantDate() != null) {
            exist.setPlantDate(patch.getPlantDate());
        }
        if (patch.getHarvestDate() != null) {
            exist.setHarvestDate(patch.getHarvestDate());
        }
        if (patch.getExpectYield() != null) {
            exist.setExpectYield(patch.getExpectYield());
        }
        if (patch.getStatus() != null) {
            if (patch.getStatus() != 1 && patch.getStatus() != 2) {
                throw new BizException("批次状态仅支持 1-生长中 / 2-已收获");
            }
            exist.setStatus(patch.getStatus());
        }
        batchMapper.updateById(exist);
        return R.ok(exist);
    }

    @DeleteMapping("/batches/{id}")
    public R<Map<String, Object>> deleteBatch(@PathVariable("id") Long id) {
        Batch exist = batchMapper.selectById(id);
        if (exist == null) {
            throw new BizException("种植批次不存在");
        }
        batchMapper.deleteById(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("deleted", true);
        return R.ok(data);
    }

    /** 收获登记：批次置为已收获，并记录实际收获日期 */
    @PostMapping("/batches/{id}/harvest")
    public R<Batch> harvest(@PathVariable("id") Long id,
                            @RequestBody(required = false) Map<String, Object> body) {
        Batch exist = batchMapper.selectById(id);
        if (exist == null) {
            throw new BizException("种植批次不存在");
        }
        if (Integer.valueOf(2).equals(exist.getStatus())) {
            throw new BizException("该批次已完成收获登记");
        }
        LocalDate date = LocalDate.now();
        if (body != null && body.get("harvestDate") != null && !String.valueOf(body.get("harvestDate")).isEmpty()) {
            try {
                date = LocalDate.parse(String.valueOf(body.get("harvestDate")));
            } catch (Exception e) {
                throw new BizException("收获日期格式应为 yyyy-MM-dd");
            }
        }
        exist.setStatus(2);
        exist.setHarvestDate(date);
        if (body != null && body.get("expectYield") != null && !String.valueOf(body.get("expectYield")).isEmpty()) {
            try {
                exist.setExpectYield(new BigDecimal(String.valueOf(body.get("expectYield"))));
            } catch (Exception e) {
                throw new BizException("产量应为数字");
            }
        }
        batchMapper.updateById(exist);
        return R.ok(exist);
    }
}
