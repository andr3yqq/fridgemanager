package com.example.smartfridge.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class QuantityIntegrationTests extends ApiIntegrationTest {

    private static String amount(int amount) {
        return "{\"amount\":" + amount + "}";
    }

    @Test
    void consumingPartOfTheStockReducesTheQuantity() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 5);

        mockMvc.perform(json(owner.as(post(Paths.consume(itemId))), amount(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(3));
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(3));
    }

    @Test
    void consumingTheLastUnitRemovesTheItemFromTheFridge() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 2);

        mockMvc.perform(json(owner.as(post(Paths.consume(itemId))), amount(2))).andExpect(status().isNoContent());

        mockMvc.perform(owner.as(get(Paths.item(itemId)))).andExpect(status().isNotFound());
        mockMvc.perform(owner.as(get(Paths.ITEMS)))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(owner.as(get(Paths.ACTIVITY)))
                .andExpect(jsonPath("$.content[?(@.action == 'ITEM_DELETED')].entityId")
                        .value((int) itemId));
    }

    @Test
    void consumingMoreThanIsInStockIsRejectedAndLeavesTheStockUntouched() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 2);

        mockMvc.perform(json(owner.as(post(Paths.consume(itemId))), amount(3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("only 2 in stock")));
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void amountMustBePositive() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 2);

        for (String body : List.of(amount(0), amount(-1), "{}")) {
            mockMvc.perform(json(owner.as(post(Paths.consume(itemId))), body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.amount").exists());
            mockMvc.perform(json(owner.as(post(Paths.restock(itemId))), body)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void restockAddsToTheQuantityUpToTheLimit() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 2);

        mockMvc.perform(json(owner.as(post(Paths.restock(itemId))), amount(4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(6));
        mockMvc.perform(json(owner.as(post(Paths.restock(itemId))), amount(100_000)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(6));
    }

    @Test
    void anotherHouseholdCannotConsumeOrRestock() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long itemId = addItem(owner, "Yoghurt", 2);
        Session intruder = register("intruder");
        createFridge(intruder, "Elsewhere");

        mockMvc.perform(json(intruder.as(post(Paths.consume(itemId))), amount(1)))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(intruder.as(post(Paths.restock(itemId))), amount(1)))
                .andExpect(status().isNotFound());
        mockMvc.perform(owner.as(get(Paths.item(itemId))))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void concurrentConsumersNeverTakeMoreThanIsInStock() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        int stock = 5;
        int consumers = 12;
        long itemId = addItem(owner, "Yoghurt", stock);

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(consumers);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < consumers; i++) {
                results.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return mockMvc.perform(json(owner.as(post(Paths.consume(itemId))), amount(1)))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        // Four consumers see a reduced quantity, the fifth empties and removes the item, the rest find nothing.
        assertThat(statuses.stream().filter(code -> code == 200)).hasSize(stock - 1);
        assertThat(statuses.stream().filter(code -> code == 204)).hasSize(1);
        assertThat(statuses.stream().filter(code -> code == 404)).hasSize(consumers - stock);
        mockMvc.perform(owner.as(get(Paths.item(itemId)))).andExpect(status().isNotFound());
    }
}
