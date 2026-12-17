package com.moonligh.contract.config;

import com.moonligh.contract.service.PlaybookService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 启动时写入示例规则包，供第一期确定性审查使用。
 */
@Component
@Profile("!test")
public class PlaybookSeedRunner implements ApplicationRunner {

    private final PlaybookService playbooks;

    public PlaybookSeedRunner(PlaybookService playbooks) {
        this.playbooks = playbooks;
    }

    @Override
    public void run(ApplicationArguments args) {
        playbooks.seed();
        playbooks.seedCivilCode506();
    }
}
