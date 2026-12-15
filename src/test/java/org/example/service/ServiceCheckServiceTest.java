package org.example.service;

import org.example.service.model.ServiceStatusResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceCheckServiceTest {

    private ServiceCheckService service;

    @BeforeEach
    void setUp() {
        service = new ServiceCheckService();
    }

    private Process createProcess(String output, int exitCode)
        throws InterruptedException {

        Process process = mock(Process.class);

        when(process.waitFor(anyLong(), eq(TimeUnit.MILLISECONDS)))
            .thenReturn(true);

        when(process.getInputStream()).thenReturn(
            new ByteArrayInputStream(
                output.getBytes(StandardCharsets.UTF_8)
            )
        );

        when(process.exitValue()).thenReturn(exitCode);

        return process;
    }

    private MockedConstruction<ProcessBuilder> mockBuilder(
        Process process) {

        return mockConstruction(
            ProcessBuilder.class,
            (builder, context) -> {
                when(builder.redirectErrorStream(true))
                    .thenReturn(builder);

                when(builder.start()).thenReturn(process);
            }
        );
    }

    @Test
    void testServiceNameRegexValidation() {
        assertTrue(service.isValidServiceName("nginx"));
        assertTrue(service.isValidServiceName("postgresql"));
        assertTrue(service.isValidServiceName("docker"));
        assertTrue(service.isValidServiceName("ssh"));
        assertTrue(service.isValidServiceName("my_service-1"));

        assertFalse(service.isValidServiceName(null));
        assertFalse(service.isValidServiceName(""));
        assertFalse(service.isValidServiceName("   "));
        assertFalse(service.isValidServiceName("nginx;whoami"));
        assertFalse(service.isValidServiceName("nginx && whoami"));
        assertFalse(service.isValidServiceName("nginx | id"));
        assertFalse(service.isValidServiceName("$(reboot)"));
        assertFalse(service.isValidServiceName("`id`"));
        assertFalse(service.isValidServiceName("../etc/init.d"));
    }

    @Test
    void testWhitelistValidation() {
        assertTrue(service.isAllowedService("nginx"));
        assertTrue(service.isAllowedService("NGINX"));
        assertTrue(service.isAllowedService("postgresql"));
        assertTrue(service.isAllowedService("docker"));
        assertTrue(service.isAllowedService("ssh"));

        assertFalse(service.isAllowedService("apache2"));
        assertFalse(service.isAllowedService("mysql"));
        assertFalse(service.isAllowedService("redis"));
        assertFalse(service.isAllowedService("nginx;whoami"));
        assertFalse(service.isAllowedService(null));
        assertFalse(service.isAllowedService("--help"));
    }

    @Test
    void testCheckServiceStatus_Active() throws Exception {
        Process process = createProcess("active\n", 0);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockConstruction(
                     ProcessBuilder.class,
                     (builder, context) -> {
                         String[] arguments =
                             (String[]) context.arguments().get(0);

                         assertArrayEquals(
                             new String[]{
                                 "systemctl",
                                 "is-active",
                                 "nginx"
                             },
                             arguments
                         );

                         when(builder.redirectErrorStream(true))
                             .thenReturn(builder);

                         when(builder.start())
                             .thenReturn(process);
                     }
                 )) {

            ServiceStatusResult result =
                service.checkServiceStatus("nginx", 1000);

            assertTrue(result.active());
            assertEquals("active", result.status());
            assertNull(result.errorMessage());

            assertEquals(1, mocked.constructed().size());

            ProcessBuilder builder = mocked.constructed().get(0);

            verify(builder).redirectErrorStream(true);
            verify(builder).start();

            verify(process).waitFor(1000, TimeUnit.MILLISECONDS);
            verify(process).getInputStream();
            verify(process).exitValue();

            verify(process, never()).destroyForcibly();
        }
    }

    @Test
    void testCheckServiceStatus_Inactive() throws Exception {
        Process process = createProcess("inactive\n", 3);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            ServiceStatusResult result =
                service.checkServiceStatus("docker", 1000);

            assertFalse(result.active());
            assertEquals("inactive", result.status());
            assertNotNull(result.errorMessage());

            assertTrue(result.errorMessage()
                .contains("код возврата: 3"));

            verify(mocked.constructed().get(0)).start();
            verify(process).exitValue();
            verify(process, never()).destroyForcibly();
        }
    }

    @Test
    void testCheckServiceStatus_Failed() throws Exception {
        Process process = createProcess("failed\n", 3);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            ServiceStatusResult result =
                service.checkServiceStatus("postgresql", 1000);

            assertFalse(result.active());
            assertEquals("failed", result.status());
            assertNotNull(result.errorMessage());

            verify(process).exitValue();
        }
    }

    @Test
    void testCheckServiceStatus_Timeout() throws Exception {
        Process process = mock(Process.class);

        when(process.waitFor(1000, TimeUnit.MILLISECONDS))
            .thenReturn(false);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            ServiceStatusResult result =
                service.checkServiceStatus("nginx", 1000);

            assertFalse(result.active());
            assertEquals("timeout", result.status());
            assertNotNull(result.errorMessage());
            assertTrue(result.errorMessage().contains("1000"));

            verify(process).waitFor(1000, TimeUnit.MILLISECONDS);
            verify(process).destroyForcibly();

            verify(process, never()).getInputStream();
            verify(process, never()).exitValue();
        }
    }

    @Test
    void testCheckServiceStatus_IOException() {
        try (MockedConstruction<ProcessBuilder> mocked =
                 mockConstruction(
                     ProcessBuilder.class,
                     (builder, context) -> {
                         when(builder.redirectErrorStream(true))
                             .thenReturn(builder);

                         when(builder.start())
                             .thenThrow(new IOException(
                                 "systemctl not found"
                             ));
                     }
                 )) {

            ServiceStatusResult result =
                service.checkServiceStatus("nginx", 1000);

            assertFalse(result.active());
            assertEquals("unavailable", result.status());
            assertNotNull(result.errorMessage());

            assertTrue(result.errorMessage()
                .contains("systemctl"));
        }
    }

    @Test
    void testCheckServiceStatus_InterruptedException()
        throws Exception {

        Process process = mock(Process.class);

        when(process.waitFor(1000, TimeUnit.MILLISECONDS))
            .thenThrow(new InterruptedException());

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            try {
                ServiceStatusResult result =
                    service.checkServiceStatus("nginx", 1000);

                assertFalse(result.active());
                assertEquals("interrupted", result.status());
                assertNotNull(result.errorMessage());

                assertTrue(Thread.currentThread().isInterrupted());

                verify(process, never()).exitValue();
            } finally {
                Thread.interrupted();
            }
        }
    }

    @Test
    void testCheckServiceStatus_EmptyOutput() throws Exception {
        Process process = createProcess("", 3);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            ServiceStatusResult result =
                service.checkServiceStatus("nginx", 1000);

            assertFalse(result.active());
            assertEquals("unknown", result.status());
            assertNotNull(result.errorMessage());
        }
    }

    @Test
    void testCheckServiceStatus_InvalidArguments() {
        try (MockedConstruction<ProcessBuilder> mocked =
                 mockConstruction(ProcessBuilder.class)) {

            assertThrows(
                IllegalArgumentException.class,
                () -> service.checkServiceStatus("nginx;whoami")
            );

            assertThrows(
                IllegalArgumentException.class,
                () -> service.checkServiceStatus("apache2")
            );

            assertThrows(
                IllegalArgumentException.class,
                () -> service.checkServiceStatus("nginx", 0)
            );

            assertThrows(
                IllegalArgumentException.class,
                () -> service.checkServiceStatus("nginx", -1)
            );

            assertThrows(
                IllegalArgumentException.class,
                () -> service.checkServiceStatus(null)
            );

            assertTrue(mocked.constructed().isEmpty());
        }
    }

    @Test
    void testCheckServiceStatus_DefaultTimeout() throws Exception {
        Process process = createProcess("active\n", 0);

        try (MockedConstruction<ProcessBuilder> mocked =
                 mockBuilder(process)) {

            ServiceStatusResult result =
                service.checkServiceStatus("nginx");

            assertTrue(result.active());

            verify(process).waitFor(3000, TimeUnit.MILLISECONDS);
        }
    }
}
