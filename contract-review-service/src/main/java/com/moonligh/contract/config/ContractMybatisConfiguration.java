package com.moonligh.contract.config;

import com.moonligh.contract.api.enums.CodeEnum;
import com.moonligh.contract.persistence.mybatis.CodeEnumTypeHandler;
import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AssignableTypeFilter;

/**
 * 注册全部数字枚举的 MyBatis TypeHandler。
 */
@Configuration
public class ContractMybatisConfiguration {

    @Bean
    ConfigurationCustomizer contractEnumTypeHandlers() {
        return configuration -> {
            ClassPathScanningCandidateComponentProvider scanner =
                    new ClassPathScanningCandidateComponentProvider(false);
            scanner.addIncludeFilter(new AssignableTypeFilter(CodeEnum.class));
            for (BeanDefinition definition : scanner.findCandidateComponents(
                    "com.moonligh.contract.api.enums")) {
                try {
                    Class<?> type = Class.forName(definition.getBeanClassName());
                    if (type.isEnum() && CodeEnum.class.isAssignableFrom(type)) {
                        @SuppressWarnings({"rawtypes", "unchecked"})
                        Class enumType = type;
                        configuration.getTypeHandlerRegistry()
                                .register(enumType, new CodeEnumTypeHandler<>(enumType));
                    }
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException("无法加载枚举 " + definition.getBeanClassName(), e);
                }
            }
        };
    }
}
