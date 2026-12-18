package org.cloud.service.billing;

import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InsufficientFundsException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.repository.CloudStorageRepository;
import org.cloud.service.service.NotificationService;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CloudManager {

    private static int totalOrdersCount = 0;
    private static double totalRevenue = 0.0;

    private final NotificationService notificationService;
    private final CloudStorageRepository repository;

    public CloudManager(NotificationService notificationService, CloudStorageRepository repository) {
        this.notificationService = notificationService;
        this.repository = repository;
    }

    public void registerSubscription(String email, CloudStorage sub) throws DuplicateSubscriptionException {
        if (!isValidEmail(email)) {
            throw new InvalidEmailException("Некорректный email: \"" + email + "\"");
        }
        if (repository.findByEmail(email).isPresent()) {
            throw new DuplicateSubscriptionException("Email " + email + " уже зарегистрирован в системе!");
        }
        repository.save(email, sub);
    }

    public void processPaymentByEmail(String email)
            throws SubscriptionNotFoundException, InsufficientFundsException {
        CloudStorage sub = repository.findByEmail(email)
                .orElseThrow(() -> new SubscriptionNotFoundException(
                        "Пользователь с email " + email + " не зарегистрирован в CloudService!"));

        double price = sub.calculateBillingPrice();
        if (sub.getBalance() < price) {
            throw new InsufficientFundsException("Недостаточно средств: баланс "
                    + sub.getBalance() + ", требуется " + price);
        }
        sub.charge(price);
        repository.save(email, sub);
        totalOrdersCount++;
        totalRevenue += price;

        notificationService.sendNotification(email,
                "Оплачена подписка \"" + sub.getName() + "\" (тариф " + sub.getTariff()
                        + "). Сумма: " + price + " руб.");
    }

    public int getDatabaseSize() {
        return repository.findAll().size();
    }

    public List<CloudStorage> findVipClients(double minPrice) {
        return repository.findAll().stream()
                .filter(s -> s.calculateBillingPrice() >= minPrice)
                .sorted(Comparator.comparingDouble(CloudStorage::calculateBillingPrice).reversed())
                .collect(Collectors.toList());
    }

    public double calculateTotalRevenue() {
        return repository.findAll().stream()
                .mapToDouble(CloudStorage::calculateBillingPrice)
                .sum();
    }

    public Map<String, Long> countByTariff() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(CloudStorage::getTariff, Collectors.counting()));
    }

    public static void printGlobalStats() {
        System.out.println("========== ОБЩАЯ СТАТИСТИКА ==========");
        System.out.println("Всего заказов : " + totalOrdersCount);
        System.out.println("Общая выручка : " + totalRevenue);
        System.out.println("======================================");
    }

    private static boolean isValidEmail(String email) {
        return email != null && email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
}