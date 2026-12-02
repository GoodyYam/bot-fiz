package org.example.command;

import org.example.service.model.AlertConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AlertsCommandTest {

    private AlertConfig config;
    private AlertsCommand command;

    @BeforeEach
    void setUp() {
        config = AlertConfig.defaults();
        command = new AlertsCommand(config);
    }

    @Test
    void testAlertsWithoutArgsShowsStatus() {
        String response = command.execute(new String[0]);
        assertTrue(response.contains("Настройки алертов"));
        assertTrue(response.contains("Статус: ВКЛ"));
        assertTrue(response.contains("85.0%"));
    }

    @Test
    void testAlertsToggleOnOff() {
        String responseOff = command.execute(new String[]{"off"});
        assertFalse(config.isEnabled());
        assertTrue(responseOff.contains("отключены"));

        String responseOn = command.execute(new String[]{"on"});
        assertTrue(config.isEnabled());
        assertTrue(responseOn.contains("включены"));
    }

    @Test
    void testAlertsUpdateValidThresholds() {
        command.execute(new String[]{"cpu", "75"});
        assertEquals(75.0, config.getCpuThreshold());

        command.execute(new String[]{"ram", "80"});
        assertEquals(80.0, config.getRamThreshold());

        command.execute(new String[]{"disk", "95.5"}); // Проверяем парсинг с точкой
        assertEquals(95.5, config.getDiskThreshold());

        command.execute(new String[]{"cooldown", "120"});
        assertEquals(120, config.getCooldownSeconds());
    }

    @Test
    void testAlertsInvalidArgumentsAreRejectedAndValuesIntact() {
        double originalCpu = config.getCpuThreshold();

        String responseTooHigh = command.execute(new String[]{"cpu", "150"});
        assertTrue(responseTooHigh.contains("Ошибка"));
        assertEquals(originalCpu, config.getCpuThreshold(), "Старое значение не должно измениться");

        String responseNotANumber = command.execute(new String[]{"disk", "abc"});
        assertTrue(responseNotANumber.contains("не является числом"));

        String responseNegativeCooldown = command.execute(new String[]{"cooldown", "-5"});
        assertTrue(responseNegativeCooldown.contains("Ошибка"));

        String responseMissingArg = command.execute(new String[]{"ram"});
        assertTrue(responseMissingArg.contains("Укажите значение"));

        String responseUnknownParam = command.execute(new String[]{"unknown_param", "10"});
        assertTrue(responseUnknownParam.contains("Использование:"));
    }
}