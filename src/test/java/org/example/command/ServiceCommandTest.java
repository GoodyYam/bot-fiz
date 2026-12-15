package org.example.command;

import org.example.service.ServiceCheckService;
import org.example.service.model.ServiceStatusResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceCommandTest {

    private ServiceCheckService service;
    private ServiceCommand command;

    @BeforeEach
    void setUp() {
        service = mock(ServiceCheckService.class);
        command = new ServiceCommand(service);

        when(service.getAllowedServices())
            .thenReturn(Set.of(
                "nginx",
                "postgresql",
                "docker",
                "ssh"
            ));
    }

    @Test
    void testMetadata() {
        assertEquals("service", command.getName());
        assertFalse(command.getDescription().isEmpty());
    }

    @Test
    void testPrivateCommand() {
        assertTrue(command.isPrivate());
    }

    @Test
    void testEmptyArguments() {
        String result = command.execute(new String[0]);

        assertTrue(result.contains("Использование: /service <name>"));
        assertTrue(result.contains("docker"));
        assertTrue(result.contains("nginx"));
        assertTrue(result.contains("postgresql"));
        assertTrue(result.contains("ssh"));

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testNullArguments() {
        String result = command.execute(null);

        assertTrue(result.contains("Использование: /service <name>"));

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testBlankArguments() {
        String result = command.execute(new String[]{"   "});

        assertTrue(result.contains("Использование: /service <name>"));

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testCommandInjectionBlocked() {
        when(service.isValidServiceName("nginx;whoami"))
            .thenReturn(false);

        String result = command.execute(
            new String[]{"nginx;whoami"}
        );

        assertTrue(result.contains("Ошибка безопасности"));

        verify(service).isValidServiceName("nginx;whoami");

        verify(service, never())
            .isAllowedService(anyString());

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testMultiArgumentInjectionBlocked() {
        when(service.isValidServiceName("nginx && whoami"))
            .thenReturn(false);

        String result = command.execute(
            new String[]{"nginx", "&&", "whoami"}
        );

        assertTrue(result.contains("Ошибка безопасности"));

        verify(service)
            .isValidServiceName("nginx && whoami");

        verify(service, never())
            .isAllowedService(anyString());

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testServiceNotInWhitelist() {
        when(service.isValidServiceName("apache2"))
            .thenReturn(true);

        when(service.isAllowedService("apache2"))
            .thenReturn(false);

        String result = command.execute(
            new String[]{"apache2"}
        );

        assertTrue(result.contains("не входит в белый список"));
        assertTrue(result.contains("nginx"));

        verify(service).isValidServiceName("apache2");
        verify(service).isAllowedService("apache2");

        verify(service, never())
            .checkServiceStatus(anyString());
    }

    @Test
    void testActiveServiceOutput() {
        when(service.isValidServiceName("nginx"))
            .thenReturn(true);

        when(service.isAllowedService("nginx"))
            .thenReturn(true);

        when(service.checkServiceStatus("nginx"))
            .thenReturn(new ServiceStatusResult(
                true,
                "active",
                null
            ));

        String result = command.execute(
            new String[]{"nginx"}
        );

        assertTrue(result.contains("Служба nginx"));
        assertTrue(result.contains("Активна (active) ✅"));

        verify(service, times(1))
            .checkServiceStatus("nginx");
    }

    @Test
    void testInactiveServiceOutput() {
        when(service.isValidServiceName("docker"))
            .thenReturn(true);

        when(service.isAllowedService("docker"))
            .thenReturn(true);

        when(service.checkServiceStatus("docker"))
            .thenReturn(new ServiceStatusResult(
                false,
                "inactive",
                "Служба остановлена (код возврата: 3)"
            ));

        String result = command.execute(
            new String[]{"docker"}
        );

        assertTrue(result.contains("Служба docker"));
        assertTrue(result.contains("Неактивна (inactive) ❌"));
        assertTrue(result.contains("код возврата: 3"));

        verify(service, times(1))
            .checkServiceStatus("docker");
    }

    @Test
    void testTimeoutOutput() {
        when(service.isValidServiceName("nginx"))
            .thenReturn(true);

        when(service.isAllowedService("nginx"))
            .thenReturn(true);

        when(service.checkServiceStatus("nginx"))
            .thenReturn(new ServiceStatusResult(
                false,
                "timeout",
                "Превышено время ожидания ответа"
            ));

        String result = command.execute(
            new String[]{"nginx"}
        );

        assertTrue(result.contains("Неактивна (timeout)"));
        assertTrue(result.contains("Превышено время ожидания"));

        verify(service).checkServiceStatus("nginx");
    }

    @Test
    void testUnavailableOutput() {
        when(service.isValidServiceName("nginx"))
            .thenReturn(true);

        when(service.isAllowedService("nginx"))
            .thenReturn(true);

        when(service.checkServiceStatus("nginx"))
            .thenReturn(new ServiceStatusResult(
                false,
                "unavailable",
                "Утилита systemctl недоступна"
            ));

        String result = command.execute(
            new String[]{"nginx"}
        );

        assertTrue(result.contains("Неактивна (unavailable)"));
        assertTrue(result.contains("systemctl недоступна"));

        verify(service).checkServiceStatus("nginx");
    }

    @Test
    void testServiceNameNormalization() {
        when(service.isValidServiceName("NGINX"))
            .thenReturn(true);

        when(service.isAllowedService("NGINX"))
            .thenReturn(true);

        when(service.checkServiceStatus("nginx"))
            .thenReturn(new ServiceStatusResult(
                true,
                "active",
                null
            ));

        String result = command.execute(
            new String[]{"NGINX"}
        );

        assertTrue(result.contains("Служба nginx"));
        assertTrue(result.contains("Активна (active)"));

        verify(service).checkServiceStatus("nginx");

        verify(service, never())
            .checkServiceStatus("NGINX");
    }
}
