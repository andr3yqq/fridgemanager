package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaginationAndFilterIntegrationTests extends ApiIntegrationTest {

    private void addItem(Session user, String name, String category, String expirationDate) throws Exception {
        mockMvc.perform(json(user.as(post(Paths.ITEMS)), """
                        {"name":"%s","quantity":1,"category":"%s","expirationDate":"%s"}
                        """.formatted(name, category, expirationDate)))
                .andExpect(status().isCreated());
    }

    private Session ownerWithThreeItems() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        addItem(owner, "Whole milk", "Dairy", "2030-01-10");
        addItem(owner, "Oat Milk", "Plant", "2030-03-01");
        addItem(owner, "Cheddar", "dairy", "2030-02-01");
        return owner;
    }

    @Test
    void itemsArePagedSortedByExpiryByDefaultAndReportTotals() throws Exception {
        Session owner = ownerWithThreeItems();

        mockMvc.perform(owner.as(get(Paths.ITEMS).param("size", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Whole milk"))
                .andExpect(jsonPath("$.content[1].name").value("Cheddar"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.last").value(false));
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("size", "2").param("page", "1")))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Oat Milk"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        Session owner = ownerWithThreeItems();

        mockMvc.perform(owner.as(get(Paths.ITEMS).param("size", "100000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS).param("size", "100000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @ParameterizedTest
    @ValueSource(strings = {"doesNotExist", "fridge.owner.password", "fridge.name", "id"})
    void sortingByAFieldOutsideTheAllowlistIsRejected(String sort) throws Exception {
        Session owner = ownerWithThreeItems();

        mockMvc.perform(owner.as(get(Paths.ITEMS).param("sort", sort))).andExpect(status().isBadRequest());
    }

    @Test
    void itemsCanBeSortedByAllowedFieldsInBothDirections() throws Exception {
        Session owner = ownerWithThreeItems();

        mockMvc.perform(owner.as(get(Paths.ITEMS).param("sort", "name,desc")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Whole milk"))
                .andExpect(jsonPath("$.content[2].name").value("Cheddar"));
    }

    @Test
    void itemsCanBeFilteredByCategoryNameAndExpiry() throws Exception {
        Session owner = ownerWithThreeItems();

        mockMvc.perform(owner.as(get(Paths.ITEMS).param("category", "DAIRY")))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("name", "milk")))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("name", "milk").param("category", "plant")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Oat Milk"));
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("expiresBefore", "2030-02-01")))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(owner.as(
                        get(Paths.ITEMS).param("expiresAfter", "2030-01-11").param("expiresBefore", "2030-02-28")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Cheddar"));
        // LIKE wildcards in the search text are matched literally.
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("name", "%")))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(owner.as(get(Paths.ITEMS).param("expiresBefore", "not-a-date")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filtersNeverReachAnotherHousehold() throws Exception {
        ownerWithThreeItems();
        Session other = register("other");
        createFridge(other, "Elsewhere");

        mockMvc.perform(other.as(get(Paths.ITEMS).param("name", "milk")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void groceryListsAndTheirItemsArePaged() throws Exception {
        Session owner = register("owner");
        createFridge(owner, "Home");
        long firstList = createGroceryList(owner, "First");
        createGroceryList(owner, "Second");
        createGroceryList(owner, "Third");
        addGroceryItem(owner, firstList, "Eggs");
        addGroceryItem(owner, firstList, "Flour");

        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS).param("size", "2").param("sort", "name")))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("First"))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(owner.as(
                        get(Paths.groceryItems(firstList)).param("size", "1").param("sort", "name")))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Eggs"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(owner.as(get(Paths.GROCERY_LISTS).param("sort", "user.password")))
                .andExpect(status().isBadRequest());
    }
}
