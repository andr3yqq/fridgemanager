-- A grocery list name is unique within its household, ignoring letter case.
-- Different households can use the same name.
CREATE UNIQUE INDEX uq_grocery_list_fridge_name ON grocery_list (fridge_id, lower(name));
