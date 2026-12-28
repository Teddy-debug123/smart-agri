package com.agri.user.interfaces.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class RegisterRequest {

    @NotBlank(message = "账号不能为空")
    @Size(min = 4, max = 32, message = "账号长度需在 4-32 位之间")
    @Pattern(regexp = "^[A-Za-z0-9_@.-]+$", message = "账号仅支持字母、数字与 _ @ . -")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6-32 位之间")
    private String password;

    private String nickname;

    private String phone;

    private String realName;

    private String farmName;
}
