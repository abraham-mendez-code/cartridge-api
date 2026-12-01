package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.Category;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class MySqlCategoryDaoTest extends BaseDaoTestClass
{
    private MySqlCategoryDao dao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlCategoryDao(dataSource);
    }

    // ── getAllCategories ──────────────────────────────────────────────────────

    @Test
    public void getAllCategories_shouldReturn_allThreeSeededCategories()
    {
        // act
        List<Category> actual = dao.getAllCategories();

        // assert
        assertNotNull(actual, "Result list should not be null.");
        assertEquals(3, actual.size(),
                "test-data.sql seeds exactly 3 categories.");
    }

    // ── getById ───────────────────────────────────────────────────────────────

    @Test
    public void getById_shouldReturn_theCorrectCategory()
    {
        // arrange
        int categoryId = 1;

        // act
        Category actual = dao.getById(categoryId);

        // assert
        assertNotNull(actual, "Category 1 exists in test-data.sql, so it should be found.");
        assertAll("every field of category 1 should match test-data.sql",
                () -> assertEquals(1, actual.getCategoryId()),
                () -> assertEquals("Electronics", actual.getName()),
                () -> assertEquals("Explore the latest gadgets and electronic devices.",
                        actual.getDescription())
        );
    }

    @Test
    public void getById_shouldReturnNull_whenCategoryDoesNotExist()
    {
        // arrange
        int missingCategoryId = 999999;

        // act
        Category actual = dao.getById(missingCategoryId);

        // assert
        assertNull(actual, "A missing id should return null, not throw an exception.");
    }

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    public void create_shouldInsert_andReturn_theNewCategory()
    {
        // arrange
        Category newCategory = new Category();
        newCategory.setName("Sports");
        newCategory.setDescription("Equipment and apparel for athletes.");

        // act
        Category created = dao.create(newCategory);

        // assert
        assertNotNull(created, "create() should return the saved category.");
        assertAll("created category should match what was inserted",
                () -> assertTrue(created.getCategoryId() > 0,
                        "A new auto-generated id should be positive."),
                () -> assertEquals("Sports", created.getName()),
                () -> assertEquals("Equipment and apparel for athletes.",
                        created.getDescription())
        );
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    public void update_shouldChange_nameAndDescription()
    {
        // arrange  — update category 2 (Fashion)
        int categoryId = 2;
        Category updated = new Category();
        updated.setName("Fashion & Accessories");
        updated.setDescription("Updated description for fashion.");

        // act
        Category result = dao.update(categoryId, updated);

        // assert
        assertNotNull(result, "update() should return the updated category.");
        assertAll("updated fields should be reflected",
                () -> assertEquals(categoryId, result.getCategoryId()),
                () -> assertEquals("Fashion & Accessories", result.getName()),
                () -> assertEquals("Updated description for fashion.",
                        result.getDescription())
        );
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    public void delete_shouldRemove_theCategory()
    {
        // arrange  — create a temporary category so we don't disturb the seeds
        Category temp = new Category();
        temp.setName("Temporary");
        temp.setDescription("Will be deleted.");
        Category created = dao.create(temp);
        int tempId = created.getCategoryId();

        // act
        dao.delete(tempId);

        // assert
        assertNull(dao.getById(tempId),
                "After delete(), getById() should return null.");
    }
}
