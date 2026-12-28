package com.agri.forecast.infrastructure.client;

import com.agri.forecast.infrastructure.config.ForecastProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外部气象源适配：不可用/未配置时返回空 Map，推演自动降级为本地趋势外推
 */
@Slf4j
@Component
public class WeatherProvider {

    private final ForecastProperties properties;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public WeatherProvider(ForecastProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getWeather().getTimeoutMs());
        factory.setReadTimeout(properties.getWeather().getTimeoutMs());
        this.restTemplate = new RestTemplate(factory);
    }

    public Map<String, Double> fetch(Long parcelId) {
        Map<String, Double> weather = new LinkedHashMap<>();
        String url = properties.getWeather().getUrl();
        if (url == null || url.trim().isEmpty()) {
            return weather;
        }
        try {
            String sep = url.contains("?") ? "&" : "?";
            String body = restTemplate.getForObject(url + sep + "parcelId=" + parcelId, String.class);
            if (body == null || body.isEmpty()) {
                return weather;
            }
            JsonNode root = objectMapper.readTree(body);
            putIfPresent(weather, "TEMP", root, "temp", "temperature");
            putIfPresent(weather, "HUMIDITY", root, "humidity", "rh");
            putIfPresent(weather, "LIGHT", root, "light", "lux");
        } catch (Exception e) {
            log.warn("外部气象源不可用，推演降级为本地趋势外推 parcelId={}, err={}", parcelId, e.getMessage());
            weather.clear();
        }
        return weather;
    }

    private void putIfPresent(Map<String, Double> map, String code, JsonNode root, String... keys) {
        for (String key : keys) {
            if (root.has(key) && root.get(key).isNumber()) {
                map.put(code, root.get(key).asDouble());
                return;
            }
        }
    }
}
