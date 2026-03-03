package com.project.modules.automation.app.services;

import com.project.modules.automation.adapter.persistence.VideoJobEventEntity;
import com.project.modules.automation.adapter.persistence.VideoJobEventJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class VideoJobCheckpointServiceAdapterTest {

    private VideoJobEventJpaRepository repo;
    private VideoJobCheckpointService service;

    @BeforeEach
    void setUp() {
        repo = mock(VideoJobEventJpaRepository.class);
        service = new VideoJobCheckpointService(repo);
    }

    @Test
    @DisplayName("createCheckpoint adapter writes event")
    void createCheckpoint_writesEvent() {
        service.createCheckpoint(1L, 10L, "job-1", "TTS_READY", Map.of("message", "ready"));

        ArgumentCaptor<VideoJobEventEntity> captor = ArgumentCaptor.forClass(VideoJobEventEntity.class);
        verify(repo, atLeastOnce()).save(captor.capture());

        VideoJobEventEntity e = captor.getValue();
        assertThat(e.getStage()).isEqualTo("TTS_READY");
        assertThat(e.getStatus()).isEqualTo("INFO");
    }

    @Test
    @DisplayName("getCheckpoints returns mapped timeline")
    void getCheckpoints_returnsList() {
        VideoJobEventEntity e = new VideoJobEventEntity();
        e.setSessionId(1L);
        e.setStage("DONE");
        e.setStatus("INFO");
        when(repo.findBySessionIdOrderByTimestampAsc(1L)).thenReturn(List.of(e));

        List<Map<String, Object>> list = service.getCheckpoints(1L, 10L);
        assertThat(list).hasSize(1);
        assertThat(list.get(0)).containsEntry("stage", "DONE");
    }
}

