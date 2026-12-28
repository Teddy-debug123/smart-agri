package com.agri.user.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 账号安全与三方授权参数（统一托管 Nacos，支持动态刷新）
 */
@Data
@Component
@ConfigurationProperties(prefix = "agri.user")
public class UserSecurityProperties {

    private Jwt jwt = new Jwt();
    private Reset reset = new Reset();
    private OAuth oauth = new OAuth();

    @Data
    public static class Jwt {
        private int accessMinutes = 120;
        private int refreshDays = 7;
    }

    @Data
    public static class Reset {
        private boolean exposeCode = true;
        private int expireMinutes = 10;
    }

    @Data
    public static class OAuth {
        private Qq qq = new Qq();
        private Wechat wechat = new Wechat();
    }

    @Data
    public static class Qq {
        private String appId = "";
        private String appKey = "";
        private String redirectUri = "";
    }

    @Data
    public static class Wechat {
        private String appId = "";
        private String appSecret = "";
        private String redirectUri = "";
        private String qrConnectUrl = "https://open.weixin.qq.com/connect/qrconnect";
    }
}
