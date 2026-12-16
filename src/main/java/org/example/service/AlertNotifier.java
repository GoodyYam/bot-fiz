package org.example.service;

import org.example.service.model.AlertMetricType;

import java.util.Map;

@FunctionalInterface
public interface AlertNotifier {
    void send(String title, Map<AlertMetricType, String> lines);
}
