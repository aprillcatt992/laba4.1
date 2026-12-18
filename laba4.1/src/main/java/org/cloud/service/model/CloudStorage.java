package org.cloud.service.model;

import lombok.Getter;
import org.cloud.service.exception.InvalidSubscriptionException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Getter
public abstract class CloudStorage {

    public static final String TARIFF_100GB = "100GB";
    public static final String TARIFF_512GB = "512GB";
    public static final String TARIFF_2TB   = "2TB";

    protected final String name;
    protected final double basePrice;
    protected final String tariff;
    protected final String ownerName;
    protected final String phone;
    protected final List<BackupOption> appliedOptions = new ArrayList<>();
    private double balance;

    protected CloudStorage(String name, double basePrice, String tariff) {
        this(name, basePrice, tariff, "—", null);
    }

    protected CloudStorage(String name, double basePrice, String tariff, String ownerName, String phone) {
        if (name == null || name.isBlank()) {
            throw new InvalidSubscriptionException("Название подписки не может быть пустым");
        }
        if (basePrice <= 0) {
            throw new InvalidSubscriptionException("Базовая цена подписки \"" + name + "\" некорректна: " + basePrice);
        }
        this.name = name;
        this.basePrice = basePrice;
        this.tariff = tariff;
        this.ownerName = ownerName;
        this.phone = phone;
    }

    public void addOption(BackupOption option) {
        if (option == null) {
            throw new IllegalArgumentException("Услуга не может быть null");
        }
        appliedOptions.add(option);
    }

    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма пополнения должна быть положительной: " + amount);
        }
        balance += amount;
    }

    public void charge(double amount) {
        if (amount <= 0 || amount > balance) {
            throw new IllegalArgumentException("Некорректная сумма списания: " + amount);
        }
        balance -= amount;
    }

    public List<BackupOption> getAppliedOptions() {
        return Collections.unmodifiableList(appliedOptions);
    }

    public abstract double calculateBillingPrice();

    protected double coefficientFor(String tariff) {
        return switch (tariff) {
            case TARIFF_100GB -> 1.0;
            case TARIFF_512GB -> 2.0;
            case TARIFF_2TB   -> 4.0;
            default -> throw new InvalidSubscriptionException("Неизвестный тариф: " + tariff);
        };
    }
}