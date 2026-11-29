package com.example.mcp

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class McpPlaygroundApplication

fun main(args: Array<String>) {
	runApplication<McpPlaygroundApplication>(*args)
}
