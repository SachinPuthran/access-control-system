package com.yourcompany.accesscontrol.extension

import com.yourcompany.accesscontrol.model.UserContext
import jakarta.servlet.http.HttpServletRequest

fun HttpServletRequest.getUserContext(): UserContext? {
    return this.getAttribute("userContext") as? UserContext
}

fun HttpServletRequest.requireUserContext(): UserContext {
    return getUserContext() ?: throw IllegalStateException("User context not found")
}