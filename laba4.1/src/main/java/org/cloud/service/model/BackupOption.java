package org.cloud.service.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString
@EqualsAndHashCode
public class BackupOption {

    private final String name;
    private double cost;

    public BackupOption(String name, double cost) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название услуги не может быть пустым");
        }
        if (cost < 0) {
            throw new IllegalArgumentException("Цена услуги не может быть отрицательной: " + cost);
        }
        this.name = name;
        this.cost = cost;
    }

    public void setCost(double cost) {
        if (cost < 0) {
            throw new IllegalArgumentException("Цена услуги не может быть отрицательной: " + cost);
        }
        this.cost = cost;
    }
}