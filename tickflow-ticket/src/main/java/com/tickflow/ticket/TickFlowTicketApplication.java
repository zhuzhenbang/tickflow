package com.tickflow.ticket;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.tickflow.ticket.mapper")
@SpringBootApplication
public class TickFlowTicketApplication {

    public static void main(String[] args) {
        SpringApplication.run(TickFlowTicketApplication.class, args);
    }
}
