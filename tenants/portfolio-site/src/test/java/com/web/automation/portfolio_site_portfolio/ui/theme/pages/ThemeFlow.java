package com.web.automation.portfolio_site_portfolio.ui.theme.pages;

import com.web.automation.portfolio_site_portfolio.helpers.PageScroll;
import com.web.automation.utils.Verify;

import java.util.List;

public class ThemeFlow {

    // The themes in the order the toggle cycles through them: id on <html>, label in the toggle's aria-label
    public static final List<String[]> THEMES = List.of(
            new String[]{"solar", "Solar"},
            new String[]{"cosmic", "Cosmic"},
            new String[]{"starlight", "Starlight"});

    private final ThemeActions actions;

    public ThemeFlow() {
        this.actions = new ThemeActions();
    }

    // The socials dock (and its theme toggle) appears once the visitor scrolls past the hero
    public void revealThemeToggle() {
        PageScroll.down(400);
    }

    public void verifyTheme(String themeId, String label) {
        Verify.equals("Theme applied to the page", themeId, actions.getAppliedTheme());
        Verify.equals("Theme kept for the next visit", themeId, actions.getStoredTheme());
        Verify.equals("Toggle names the current theme", "Switch theme (current: " + label + ")", actions.getThemeToggleLabel());
    }

    // Each click moves to the next theme, and after the last one it starts again
    public void verifyToggleCyclesThroughThemes() {
        String[] first = THEMES.get(0);
        verifyTheme(first[0], first[1]);
        for (int i = 1; i <= THEMES.size(); i++) {
            String[] next = THEMES.get(i % THEMES.size());
            actions.clickThemeToggle();
            verifyTheme(next[0], next[1]);
        }
    }

    public void switchToTheme(String themeId) {
        for (int i = 0; i < THEMES.size() && !themeId.equals(actions.getAppliedTheme()); i++) {
            actions.clickThemeToggle();
        }
        Verify.equals("Theme chosen", themeId, actions.getAppliedTheme());
    }

    public void reloadPage() {
        actions.reloadPage();
    }
}
