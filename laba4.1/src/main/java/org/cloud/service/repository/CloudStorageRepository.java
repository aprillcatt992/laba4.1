package org.cloud.service.repository;

import org.cloud.service.exception.DataAccessException;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CloudStorageRepository {

    private static final String DEFAULT_URL = "jdbc:h2:./data/cloudservice_db";

    private final String url;

    public CloudStorageRepository() {
        this(DEFAULT_URL);
    }

    public CloudStorageRepository(String url) {
        this.url = url;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url);
    }

    public void initDatabase() {
        String script = readResource("schema.sql");
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {
            for (String command : script.split(";")) {
                if (!command.trim().isEmpty()) {
                    statement.execute(command.trim());
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка инициализации базы данных", e);
        }
    }

    private String readResource(String name) {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(name)) {
            if (is == null) {
                throw new DataAccessException("Ресурс не найден: " + name);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Не удалось прочитать ресурс " + name, e);
        }
    }

    public void save(String email, CloudStorage sub) {
        String merge = "MERGE INTO subscriptions " +
                "(email, phone, owner_name, sub_type, tariff, plan_name, base_price, licenses_count, balance) " +
                "KEY(email) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement(merge)) {
            ps.setString(1, email);
            ps.setString(2, sub.getPhone());
            ps.setString(3, sub.getOwnerName());
            ps.setString(4, sub instanceof CorporateCloudStorage ? "CORPORATE" : "USER");
            ps.setString(5, sub.getTariff());
            ps.setString(6, sub.getName());
            ps.setDouble(7, sub.getBasePrice());
            ps.setInt(8, sub instanceof CorporateCloudStorage corp
                    ? corp.getActiveLicensesCount() : 1);
            ps.setDouble(9, sub.getBalance());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка сохранения подписки " + email, e);
        }

        String delete = "DELETE FROM subscription_options WHERE subscription_email = ?";
        String insert = "INSERT INTO subscription_options " +
                "(subscription_email, option_name, option_price) VALUES (?, ?, ?)";
        try (Connection connection = getConnection();
             PreparedStatement del = connection.prepareStatement(delete);
             PreparedStatement ins = connection.prepareStatement(insert)) {
            del.setString(1, email);
            del.executeUpdate();
            for (BackupOption option : sub.getAppliedOptions()) {
                ins.setString(1, email);
                ins.setString(2, option.getName());
                ins.setDouble(3, option.getCost());
                ins.addBatch();
            }
            ins.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка сохранения опций подписки " + email, e);
        }
    }

    public Optional<CloudStorage> findByEmail(String email) {
        String sql = "SELECT * FROM subscriptions WHERE email = ?";
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                CloudStorage sub = mapRow(rs);
                loadOptions(email, sub);
                return Optional.of(sub);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка поиска подписки " + email, e);
        }
    }

    private CloudStorage mapRow(ResultSet rs) throws SQLException {
        String tariff = rs.getString("tariff");
        String name = rs.getString("plan_name");
        double basePrice = rs.getDouble("base_price");
        String ownerName = rs.getString("owner_name");
        String phone = rs.getString("phone");

        CloudStorage sub;
        if ("CORPORATE".equals(rs.getString("sub_type"))) {
            sub = new CorporateCloudStorage(name, basePrice, tariff,
                    rs.getInt("licenses_count"), ownerName, phone);
        } else {
            sub = new UserCloudStorage(name, basePrice, tariff, ownerName, phone);
        }
        double balance = rs.getDouble("balance");
        if (balance > 0) {
            sub.deposit(balance);
        }
        return sub;
    }

    private void loadOptions(String email, CloudStorage sub) {
        String sql = "SELECT option_name, option_price FROM subscription_options WHERE subscription_email = ?";
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sub.addOption(new BackupOption(
                            rs.getString("option_name"),
                            rs.getDouble("option_price")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка загрузки опций " + email, e);
        }
    }

    public List<CloudStorage> findAll() {
        List<CloudStorage> result = new ArrayList<>();
        for (String email : findAllEmails()) {
            findByEmail(email).ifPresent(result::add);
        }
        return result;
    }

    public List<String> findAllEmails() {
        List<String> emails = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement("SELECT email FROM subscriptions");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                emails.add(rs.getString("email"));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка чтения email-адресов", e);
        }
        return emails;
    }
}