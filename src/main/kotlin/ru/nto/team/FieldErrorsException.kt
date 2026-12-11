package ru.nto.team

class FieldErrorsException(val errors: Map<String, String>) : RuntimeException()
