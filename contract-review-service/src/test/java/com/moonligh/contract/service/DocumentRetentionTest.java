package com.moonligh.contract.service;

import com.moonligh.contract.persistence.mapper.DocumentMapper;
import com.moonligh.contract.persistence.mapper.ReviewMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentRetentionTest {

    @Mock private DocumentMapper documentMapper;
    @Mock private ReviewMapper reviewMapper;

    @Test
    void expiredDocumentIsClearedAndReviewStays() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 17, 8, 0);
        when(documentMapper.findRetentionDue(now.minusDays(1), 100)).thenReturn(List.of(9L));
        new DocumentRetention(documentMapper, reviewMapper, 1).purge(now);
        verify(documentMapper).clearRetainedBody(9L, now);
        verify(reviewMapper).markRetentionExpired(9L, now);
    }

    @Test
    void unexpiredCutoffIsOneRetentionDay() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 17, 8, 0);
        when(documentMapper.findRetentionDue(any(), anyInt())).thenReturn(List.of());
        new DocumentRetention(documentMapper, reviewMapper, 1).purge(now);
        verify(documentMapper).findRetentionDue(now.minusDays(1), 100);
        verify(documentMapper, never()).clearRetainedBody(any(), any());
    }

    @Test
    void zeroDaysDoesNotDelete() {
        new DocumentRetention(documentMapper, reviewMapper, 0)
                .purge(LocalDateTime.of(2026, 12, 17, 8, 0));
        verify(documentMapper, never()).findRetentionDue(any(), anyInt());
        verify(documentMapper, never()).clearRetainedBody(any(), any());
    }
}
