package com.moonligh.contract.service;

import com.moonligh.contract.persistence.mapper.DocumentMapper;
import com.moonligh.contract.persistence.mapper.ReviewMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 按保留天数清空到期合同正文。天数为 0 时不删除。
 */
@Component
public class DocumentRetention {

    private static final int BATCH = 100;

    private final DocumentMapper documentMapper;
    private final ReviewMapper reviewMapper;
    private final int retentionDays;

    public DocumentRetention(DocumentMapper documentMapper, ReviewMapper reviewMapper,
                             @Value("${contract.retention-days:0}") int retentionDays) {
        this.documentMapper = documentMapper;
        this.reviewMapper = reviewMapper;
        this.retentionDays = retentionDays;
    }

    /**
     * 清空早于保留期的正文。
     *
     * @param now 当前时间
     */
    public void purge(LocalDateTime now) {
        // 默认 0 天，不删除任何文档。
        if (retentionDays <= 0 || now == null) {
            return;
        }
        LocalDateTime cutoff = now.minusDays(retentionDays);
        while (true) {
            List<Long> ids = documentMapper.findRetentionDue(cutoff, BATCH);
            // 这一批没有到期文档就停。
            if (ids == null || ids.isEmpty()) {
                return;
            }
            // 逐条清空正文，并给对应审查记下保留期满。
            for (Long id : ids) {
                if (id == null) {
                    continue;
                }
                documentMapper.clearRetainedBody(id, now);
                reviewMapper.markRetentionExpired(id, now);
            }
            // 不足一批说明已经扫完。
            if (ids.size() < BATCH) {
                return;
            }
        }
    }
}
