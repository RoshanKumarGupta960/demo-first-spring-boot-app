package com.example.demo.service.impl;

import org.springframework.stereotype.Service;
import com.example.demo.service.interfaces.MathService;

/**
 * Implementation of MathService.
 */
@Service
public class MathServiceImpl implements MathService {

    @Override
    public int add(int val1, int val2) {
        // perform simple addition and return the result
        return val1 + val2;
    }

}
