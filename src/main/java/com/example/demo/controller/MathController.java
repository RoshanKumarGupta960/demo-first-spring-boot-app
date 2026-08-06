package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.service.interfaces.MathService;

/**
 * REST controller exposing simple math endpoints.
 */
@RestController
@RequestMapping("/api/math")
public class MathController {

    private final MathService mathService;

    public MathController(MathService mathService) {
        this.mathService = mathService;
    }

    /**
     * Add two integers and return the sum.
     * Example: GET /api/math/add?val1=2&val2=3
     */
    @GetMapping("/add")
    public int add(@RequestParam int val1, @RequestParam int val2) {
        return mathService.add(val1, val2);
    }

}
