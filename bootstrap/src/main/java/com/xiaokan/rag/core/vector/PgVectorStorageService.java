package com.xiaokan.rag.core.vector;

import com.xiaokan.knowledge.dao.entity.VectorDO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PgVectorStorageService implements VectorStorageService {
    private final JdbcTemplate jdbcTemplate;

    private static final String INSERT_SQL = """
            INSERT INTO t_vector (chunk_id, knowledge_base_id, embedding)
            VALUES (?, ?, ?::vector)
            """;

    @Override
    public void insertBatch(List<VectorDO> vectors) {
        if (vectors == null || vectors.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(INSERT_SQL, vectors, vectors.size(), (ps, v) -> {
            ps.setString(1, v.getChunkId());
            ps.setString(2, v.getKnowledgeBaseId());
            ps.setString(3, v.getEmbedding());
        });
    }

    @Override
    public void deleteByChunkIds(List<String> chunkIds) {
        if (chunkIds == null || chunkIds.isEmpty()) {
            return;
        }
        String placeholders = chunkIds.stream().map(id -> "?").collect(Collectors.joining(", "));
        jdbcTemplate.update(
                "DELETE FROM t_vector WHERE chunk_id IN (" + placeholders + ")",
                chunkIds.toArray()
        );
    }
}
