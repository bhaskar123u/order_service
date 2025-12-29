package com.bsharan.order_service.controllers;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
public class HealthController {

    @GetMapping("/health")
    public String health() throws UnknownHostException {
        return "OK from " + InetAddress.getLocalHost().getHostName();
    }
}

