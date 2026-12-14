package com.bibleauction.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * When the frontend is bundled into the jar (production), client-side routes such as /room/B7K92X
 * must return the single-page app's index.html instead of a 404.
 */
@Controller
public class SpaController {

    @GetMapping({"/create", "/join", "/rules", "/account", "/room/{code}"})
    public String index() {
        return "forward:/index.html";
    }
}
