package com.shailesh.aryaai.core

import kotlin.math.*

/**
 * Safe recursive-descent math evaluator, percentage calculator, unit converter,
 * and basic linear/quadratic equation solver. Never uses eval() or script engines.
 */
object SafeMathEvaluator {

    fun evaluate(rawExpression: String): AryaResult<Double> {
        val cleaned = rawExpression
            .lowercase()
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", Math.PI.toString())
            .replace("pi", Math.PI.toString())
            .replace(",", "")
            .replace(Regex("\\s+"), "")
        if (cleaned.isBlank()) return AryaResult.Failure(AryaError.Validation("Empty expression"))
        if (cleaned.length > 256) return AryaResult.Failure(AryaError.Validation("Expression too long"))

        return try {
            val parser = Parser(cleaned)
            val result = parser.parseExpression()
            if (!parser.isAtEnd()) {
                AryaResult.Failure(AryaError.Validation("Unexpected character '${parser.peek()}'"))
            } else if (result.isNaN() || result.isInfinite()) {
                AryaResult.Failure(AryaError.Validation("Result is undefined or infinite"))
            } else {
                AryaResult.Success(result)
            }
        } catch (e: IllegalArgumentException) {
            AryaResult.Failure(AryaError.Validation(e.message ?: "Invalid math expression"))
        }
    }

    fun calculatePercentage(part: Double, percent: Double): Double = (part * percent) / 100.0

    fun formatNumber(value: Double): String {
        val rounded = round(value)
        return if (abs(value - rounded) < 1e-9 && abs(value) < 1e15) {
            rounded.toLong().toString()
        } else {
            "%.6f".format(value).trimEnd('0').trimEnd('.')
        }
    }

    fun convertUnit(value: Double, fromUnit: String, toUnit: String): AryaResult<Double> {
        val f = fromUnit.trim().lowercase()
        val t = toUnit.trim().lowercase()
        if (f == t) return AryaResult.Success(value)

        // Temperature
        if (f in setOf("c", "f", "k") && t in setOf("c", "f", "k")) {
            val celsius = when (f) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            val result = when (t) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                else -> celsius + 273.15
            }
            return AryaResult.Success(result)
        }

        // Length (base: meter)
        val lengthToMeter = mapOf(
            "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
            "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344
        )
        if (f in lengthToMeter && t in lengthToMeter) {
            return AryaResult.Success(value * lengthToMeter.getValue(f) / lengthToMeter.getValue(t))
        }

        // Weight (base: gram)
        val weightToGram = mapOf(
            "mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.349523125, "lb" to 453.59237
        )
        if (f in weightToGram && t in weightToGram) {
            return AryaResult.Success(value * weightToGram.getValue(f) / weightToGram.getValue(t))
        }

        // Data (base: byte)
        val dataToByte = mapOf(
            "b" to 1.0, "kb" to 1024.0, "mb" to 1024.0 * 1024.0,
            "gb" to 1024.0.pow(3), "tb" to 1024.0.pow(4)
        )
        if (f in dataToByte && t in dataToByte) {
            return AryaResult.Success(value * dataToByte.getValue(f) / dataToByte.getValue(t))
        }

        return AryaResult.Failure(AryaError.Validation("Unsupported unit conversion: $fromUnit -> $toUnit"))
    }

    /** Solves ax^2 + bx + c = 0 (or bx + c = 0 if a == 0). */
    fun solveQuadratic(a: Double, b: Double, c: Double): AryaResult<List<Double>> {
        if (abs(a) < 1e-12) {
            if (abs(b) < 1e-12) return AryaResult.Failure(AryaError.Validation("Not a valid equation"))
            return AryaResult.Success(listOf(-c / b))
        }
        val disc = b * b - 4 * a * c
        return when {
            disc < 0 -> AryaResult.Failure(AryaError.Validation("No real roots (discriminant < 0)"))
            abs(disc) < 1e-12 -> AryaResult.Success(listOf(-b / (2 * a)))
            else -> {
                val s = sqrt(disc)
                AryaResult.Success(listOf((-b + s) / (2 * a), (-b - s) / (2 * a)))
            }
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= src.length
        fun peek(): Char = src[pos]
        private fun eat(ch: Char): Boolean {
            if (!isAtEnd() && src[pos] == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when {
                    eat('*') -> x * parsePower()
                    eat('/') -> {
                        val d = parsePower()
                        if (abs(d) < 1e-15) throw IllegalArgumentException("Division by zero")
                        x / d
                    }
                    eat('%') -> {
                        val d = parsePower()
                        if (abs(d) < 1e-15) throw IllegalArgumentException("Modulo by zero")
                        x % d
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            var x = parseUnary()
            if (eat('^')) x = x.pow(parsePower())
            return x
        }

        private fun parseUnary(): Double = when {
            eat('+') -> parseUnary()
            eat('-') -> -parseUnary()
            else -> parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (eat('(')) {
                val x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Missing closing parenthesis")
                return x
            }
            val start = pos
            if (!isAtEnd() && (src[pos].isDigit() || src[pos] == '.')) {
                while (!isAtEnd() && (src[pos].isDigit() || src[pos] == '.')) pos++
                return src.substring(start, pos).toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number")
            }
            if (!isAtEnd() && src[pos].isLetter()) {
                while (!isAtEnd() && src[pos].isLetter()) pos++
                val name = src.substring(start, pos)
                if (name == "e") return Math.E
                val arg = parsePrimary()
                return when (name) {
                    "sqrt" -> {
                        if (arg < 0) throw IllegalArgumentException("Square root of negative number")
                        sqrt(arg)
                    }
                    "abs" -> abs(arg)
                    "sin" -> sin(Math.toRadians(arg))
                    "cos" -> cos(Math.toRadians(arg))
                    "tan" -> tan(Math.toRadians(arg))
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "ceil" -> ceil(arg)
                    "floor" -> floor(arg)
                    else -> throw IllegalArgumentException("Unknown function: $name")
                }
            }
            throw IllegalArgumentException("Unexpected token at position $pos")
        }
    }
}
