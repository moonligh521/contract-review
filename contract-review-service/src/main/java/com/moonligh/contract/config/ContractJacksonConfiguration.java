package com.moonligh.contract.config;

import com.moonligh.contract.api.jackson.CodeEnumModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ContractJacksonConfiguration {
    @Bean
    CodeEnumModule contractCodeEnumModule() {
        return new CodeEnumModule();
    }
}
