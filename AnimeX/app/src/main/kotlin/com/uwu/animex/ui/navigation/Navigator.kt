package com.uwu.animex.ui.navigation

import top.yukonga.miuix.kmp.nav.core.NavBackStack

class Navigator(
    private val stack: NavBackStack,
) {
    fun push(route: Route) {
        stack.add(route)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replaceTop(route: Route) {
        stack[stack.lastIndex] = route
    }

    /** Closes the login page and everything above it. */
    fun closeLogin() {
        val index = stack.indexOfLast { it is Route.Login }
        if (index > 0) {
            while (stack.size > index) stack.removeAt(stack.lastIndex)
        }
    }
}
