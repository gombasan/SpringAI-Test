package com.gombasan.mcpplayground

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class HelloController {

    @GetMapping("/api/hello")
    fun hello(@RequestParam(defaultValue = "Kotlin") name: String): HelloResponse {
        return HelloResponse(message = "Hello, $name!")
    }
}

data class HelloResponse(val message: String)
