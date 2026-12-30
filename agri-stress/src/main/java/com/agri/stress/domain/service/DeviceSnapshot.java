package com.agri.stress.domain.service;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DeviceSnapshot {

    private List<String> types = new ArrayList<>();
    private boolean irrigationPresent;
    private boolean irrigationOnline;
    private boolean fanPresent;
    private boolean fanOnline;
    private boolean shadePresent;
    private boolean shadeOnline;

    public boolean hasAnyActuator() {
        return irrigationPresent || fanPresent || shadePresent;
    }
}
