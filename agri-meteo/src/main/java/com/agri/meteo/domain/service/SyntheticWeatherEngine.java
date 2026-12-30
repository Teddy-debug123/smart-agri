package com.agri.meteo.domain.service;

import com.agri.meteo.domain.model.ClimateZone;
import com.agri.meteo.domain.model.Confidence;
import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.domain.model.WeatherPoint;
import com.agri.meteo.infrastructure.config.MeteoProperties;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Component
public class SyntheticWeatherEngine {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final long EPOCH_HOURS_BASE = 1751040000L;

    private final MeteoProperties props;

    public SyntheticWeatherEngine(MeteoProperties properties) {
        this.props = properties;
    }

    public List<WeatherPoint> history(MeteoSpot spot, LocalDateTime anchor, int hours) {
        int h = clamp(hours, 1, props.getHistoryHours());
        List<WeatherPoint> list = new ArrayList<>();
        LocalDateTime end = anchor.withMinute(0).withSecond(0).withNano(0);
        for (int i = h; i >= 0; i--) {
            LocalDateTime t = end.minusHours(i);
            WeatherPoint p = point(spot, t);
            p.setConfidence(Confidence.AUTHORITATIVE.name());
            p.setConfidenceLabel(Confidence.AUTHORITATIVE.getLabel());
            p.setSource(Confidence.AUTHORITATIVE.getSource());
            list.add(p);
        }
        return list;
    }

    public List<WeatherPoint> forecast(MeteoSpot spot, LocalDateTime anchor, int hours) {
        int h = clamp(hours, 1, props.getForecastHours());
        List<WeatherPoint> list = new ArrayList<>();
        LocalDateTime start = anchor.withMinute(0).withSecond(0).withNano(0);
        for (int i = 1; i <= h; i++) {
            LocalDateTime t = start.plusHours(i);
            WeatherPoint p = point(spot, t);
            Confidence c = i <= props.getCacheAfterHours() ? Confidence.COMMERCIAL : Confidence.CACHE;
            p.setConfidence(c.name());
            p.setConfidenceLabel(c.getLabel());
            p.setSource(c.getSource());

            double spread = (0.5 + 0.085 * i + p.getCloud() / 100.0 * 0.7 + p.getPrecipProb() * 0.01)
                    * (c == Confidence.CACHE ? 1.8 : 1.0);
            p.setLowerBound(round1(p.getTemp() - spread));
            p.setUpperBound(round1(p.getTemp() + spread));
            list.add(p);
        }
        return list;
    }

    public WeatherPoint point(MeteoSpot spot, LocalDateTime t) {
        ClimateZone z = ClimateZone.valueOf(spot.getZone());
        long epochHour = epochHour(t);
        int seed = Math.abs((spot.seed() + props.getSeedSalt()).hashCode() % 997);
        double phase = Math.toRadians(seed % 360);
        double doy = t.getDayOfYear();
        double hour = t.getHour() + t.getMinute() / 60.0;

        double seasonal = Math.sin(2 * Math.PI * (doy - 110) / 365.0);
        double diurnal = Math.sin(2 * Math.PI * (hour - 9) / 24.0);

        double wet1 = 0.5 + 0.5 * Math.sin(2 * Math.PI * epochHour / 84.0 + phase * 0.7);
        double wet2 = 0.5 + 0.5 * Math.sin(2 * Math.PI * epochHour / 31.0 + phase * 1.9);
        double wetness = clamp(0.6 * wet1 + 0.4 * wet2, 0, 1);
        double noise = pseudo(epochHour, seed);

        double cloud = clamp(z.getCloudBase() + 44 * (wetness - 0.5) + 12 * noise, 2, 100);
        double precipProb = clamp((cloud - 60) / 40.0 * 100 * (0.55 + 0.45 * wetness), 0, 95);
        double precip = precipProb > 35
                ? (precipProb - 35) / 65.0 * 3.4 * z.getPrecipScale() * (0.55 + 0.45 * Math.abs(noise))
                : 0;

        double temp = z.getMeanTemp() + z.getSeasonAmp() * seasonal
                + z.getDiurnalAmp() * diurnal * (1 - cloud / 220.0)
                - 0.014 * cloud - 0.42 * precip + 1.5 * noise;

        double humidity = clamp(z.getHumidityBase() + 20 * (wetness - 0.5) - 11 * diurnal
                + 9 * precip / (1 + precip) + 4 * noise, 8, 96);

        double windSpeed = clamp(z.getWindBase() * (0.62 + 0.72 * wetness)
                + 1.7 * Math.abs(noise) + 0.22 * precip, 0, 28);
        double dirWave = Math.sin(2 * Math.PI * epochHour / 120.0 + phase);
        int windDir = (int) Math.round((225 + 95 * dirWave) % 360);

        double decl = Math.toRadians(23.45) * Math.sin(2 * Math.PI * (284 + doy) / 365.0);
        double sinElev = Math.sin(Math.toRadians(spot.getLat())) * Math.sin(decl)
                + Math.cos(Math.toRadians(spot.getLat())) * Math.cos(decl)
                * Math.cos(Math.toRadians(15 * (hour - 12)));
        double elev = Math.max(0, sinElev);
        double clearSky = Math.pow(elev, 1.05);
        double radiation = 1050 * clearSky * (1 - 0.72 * cloud / 100.0);
        double uv = clamp(z.getUvBase() * Math.pow(elev, 1.35) * (1 - 0.72 * cloud / 100.0), 0, 12);
        double light = radiation * 118;
        boolean sunshine = elev > 0.06 && cloud < 62 && precip < 0.15;

        double dew = dewPoint(temp, humidity);
        double pressure = 1013.25 * Math.exp(-spot.getElevation() / 8400.0) + 3.6 * (wetness - 0.5);

        WeatherPoint p = new WeatherPoint();
        p.setTime(t.format(FMT));
        p.setTemp(round1(temp));
        p.setHumidity(round1(humidity));
        p.setWindSpeed(round1(windSpeed));
        p.setWindDir(windDir);
        p.setWindDirText(dirText(windDir));
        p.setWindScale(beaufort(windSpeed));
        p.setCloud(round1(cloud));
        p.setPrecip(round1(precip));
        p.setPrecipProb(round1(precipProb));
        p.setUv(round1(uv));
        p.setDew(round1(dew));
        p.setLight(Math.round(light));
        p.setSunshine(sunshine);
        p.setPressure(round1(pressure));
        return p;
    }

    private double dewPoint(double temp, double humidity) {
        double rh = clamp(humidity, 1, 100) / 100.0;
        double a = 17.27;
        double b = 237.7;
        double gamma = (a * temp) / (b + temp) + Math.log(rh);
        return (b * gamma) / (a - gamma);
    }

    private int beaufort(double speed) {
        double[] bounds = {0.3, 1.6, 3.4, 5.5, 8.0, 10.8, 13.9, 17.2, 20.8, 24.5, 28.5};
        for (int i = 0; i < bounds.length; i++) {
            if (speed < bounds[i]) {
                return i;
            }
        }
        return 12;
    }

    private String dirText(int deg) {
        String[] names = {"北风", "东北风", "东风", "东南风", "南风", "西南风", "西风", "西北风"};
        int idx = (int) Math.round(deg / 45.0) % 8;
        return names[idx];
    }

    private long epochHour(LocalDateTime t) {
        long days = t.toLocalDate().toEpochDay();
        return EPOCH_HOURS_BASE + days * 24 + t.getHour();
    }

    private double pseudo(long epochHour, int seed) {
        double h = epochHour;
        double v = Math.sin(h * 0.7391 + seed * 1.7)
                + 0.6 * Math.sin(h * 0.2113 + seed * 0.9)
                + 0.3 * Math.cos(h * 1.3177 + seed * 0.31);
        return v / 1.9;
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
