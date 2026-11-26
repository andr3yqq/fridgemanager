package com.example.smartfridge.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

class OptimisticLockingIntegrationTests extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void updateFromAStaleCopyIsRejectedWith409AndDoesNotOverwrite() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");
        long itemId = addItem(owner, "Milk", 2);
        long versionBothRead =
                readLong(mockMvc.perform(owner.as(get(Paths.item(itemId)))).andReturn(), "$.version");

        mockMvc.perform(json(owner.as(put(Paths.item(itemId))), TestBodies.item("Milk", 5, versionBothRead)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.version").value(versionBothRead + 1));
        mockMvc.perform(json(member.as(put(Paths.item(itemId))), TestBodies.item("Milk", 1, versionBothRead)))
                .andExpect(status().isConflict());

        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(5));
    }

    @Test
    void updateWithoutVersionIsRejected() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 2);

        mockMvc.perform(json(owner.as(put(Paths.item(itemId))), TestBodies.item("Milk", 5)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void twoSimultaneousUpdatesProduceOneSuccessAndOneConflict() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        Session member = joinAsMember(owner, "member");
        long itemId = addItem(owner, "Milk", 2);
        long version =
                readLong(mockMvc.perform(owner.as(get(Paths.item(itemId)))).andReturn(), "$.version");

        CyclicBarrier startTogether = new CyclicBarrier(2);
        Callable<Integer> ownerUpdate = () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            return mockMvc.perform(json(owner.as(put(Paths.item(itemId))), TestBodies.item("Milk", 10, version)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };
        Callable<Integer> memberUpdate = () -> {
            startTogether.await(10, TimeUnit.SECONDS);
            return mockMvc.perform(json(member.as(put(Paths.item(itemId))), TestBodies.item("Milk", 20, version)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };
        List<Integer> statuses;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(ownerUpdate);
            Future<Integer> second = executor.submit(memberUpdate);
            statuses = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        MvcResult stored = mockMvc.perform(owner.as(get(Paths.item(itemId)))).andReturn();
        assertEquals(version + 1, readLong(stored, "$.version"));
        assertThat(((Number) read(stored, "$.quantity")).intValue()).isIn(10, 20);
    }

    @Test
    void auditColumnsAreFilledAutomatically() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Milk", 2);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select created_at, updated_at, created_by, version from item_record where id = ?", itemId);

        assertNotNull(row.get("created_at"));
        assertNotNull(row.get("updated_at"));
        assertEquals(owner.username(), row.get("created_by"));
        assertEquals(0L, ((Number) row.get("version")).longValue());
    }
}
