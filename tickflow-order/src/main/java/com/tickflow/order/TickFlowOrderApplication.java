package com.tickflow.order;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@EnableFeignClients
@MapperScan("com.tickflow.order.mapper")
@SpringBootApplication
public class TickFlowOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(TickFlowOrderApplication.class, args);
    }
}
