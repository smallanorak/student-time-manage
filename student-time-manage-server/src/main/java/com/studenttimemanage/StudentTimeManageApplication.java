package com.studenttimemanage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 学生时间管理后端启动类。位于根包，组件扫描覆盖各业务模块。
 */
@SpringBootApplication
@EnableScheduling
public class StudentTimeManageApplication {

    public static void main(String[] args) {
        SpringApplication.run(StudentTimeManageApplication.class, args);
    }
}
