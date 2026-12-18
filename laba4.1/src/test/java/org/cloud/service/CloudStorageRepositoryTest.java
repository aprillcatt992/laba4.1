package org.cloud.service;

import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;
import org.cloud.service.repository.CloudStorageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CloudStorageRepositoryTest {

    private CloudStorageRepository repository;

    @BeforeEach
    void setUp() {
        // Уникальная in-memory БД на каждый тест — данные не смешиваются
        String url = "jdbc:h2:mem:test_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1";
        repository = new CloudStorageRepository(url);
        repository.initDatabase();
    }

    @Test
    void saveAndLoadUserWithOptions() {
        UserCloudStorage original = new UserCloudStorage(
                "Подписка 512GB", 500, UserCloudStorage.TARIFF_512GB, "Иван Петров", "+79001234567");
        original.addOption(new BackupOption("Ежедневный бэкап", 50));
        original.addOption(new BackupOption("Почасовой бэкап", 120));
        double expectedPrice = 500 * 2.0 + 50 + 120;

        repository.save("ivan@mail.ru", original);
        CloudStorage loaded = repository.findByEmail("ivan@mail.ru").orElseThrow();

        assertEquals(expectedPrice, loaded.calculateBillingPrice(), 0.001);
        assertEquals("Подписка 512GB", loaded.getName());
        assertEquals("Иван Петров", loaded.getOwnerName());
        assertEquals("+79001234567", loaded.getPhone());
        assertEquals(2, loaded.getAppliedOptions().size());
    }

    @Test
    void saveAndLoadCorporateWithLicenses() {
        CorporateCloudStorage original = new CorporateCloudStorage(
                "Корпоративная 2TB", 500, CorporateCloudStorage.TARIFF_2TB, 5,
                "ООО «Облако»", "+74950001122");
        original.addOption(new BackupOption("Ежедневный бэкап", 50));
        double expectedPrice = (500 * 4.0 + 50) * 5;

        repository.save("corp@business.ru", original);
        CloudStorage loaded = repository.findByEmail("corp@business.ru").orElseThrow();

        assertEquals(expectedPrice, loaded.calculateBillingPrice(), 0.001);
        assertEquals(5, ((CorporateCloudStorage) loaded).getActiveLicensesCount());
    }

    @Test
    void balanceIsPersisted() {
        UserCloudStorage original = new UserCloudStorage(
                "Подписка 100GB", 500, UserCloudStorage.TARIFF_100GB, "Иван", null);
        original.deposit(3000);

        repository.save("bal@mail.ru", original);
        CloudStorage loaded = repository.findByEmail("bal@mail.ru").orElseThrow();

        assertEquals(3000, loaded.getBalance(), 0.001);
    }

    @Test
    void findByEmailReturnsEmptyWhenAbsent() {
        assertTrue(repository.findByEmail("nobody@mail.ru").isEmpty());
    }

    @Test
    void findAllReturnsEverything() {
        repository.save("a@mail.ru", new UserCloudStorage("Подписка 100GB", 500,
                UserCloudStorage.TARIFF_100GB, "А", null));
        repository.save("b@mail.ru", new UserCloudStorage("Подписка 2TB", 500,
                UserCloudStorage.TARIFF_2TB, "Б", null));

        assertEquals(2, repository.findAll().size());
        assertEquals(2, repository.findAllEmails().size());
    }

    @Test
    void reSaveUpdatesSameEmail() {
        repository.save("same@mail.ru", new UserCloudStorage("Подписка 100GB", 500,
                UserCloudStorage.TARIFF_100GB, "Иван", null));
        repository.save("same@mail.ru", new UserCloudStorage("Подписка 2TB", 500,
                UserCloudStorage.TARIFF_2TB, "Иван Иванов", "+79001112233"));

        CloudStorage loaded = repository.findByEmail("same@mail.ru").orElseThrow();
        assertEquals(500 * 4.0, loaded.calculateBillingPrice(), 0.001);
        assertEquals("Иван Иванов", loaded.getOwnerName());
        assertEquals(1, repository.findAll().size());
    }
}