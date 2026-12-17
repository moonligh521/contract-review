package com.moonligh.contract;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 合同审查启动入口。中间件与挂号助手同一套：MySQL、Redis、RocketMQ、XXL-JOB、Redisson。
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.moonligh.contract.persistence.mapper")
public class ContractReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContractReviewApplication.class, args);
    }
}
