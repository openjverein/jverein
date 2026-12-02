package de.jost_net.JVerein.gui.menu;

import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.parts.CheckedContextMenuItem;

/**
 * Kontextmenüeintrag mit wählbarem Shortcut-Gültigkeitsbereich in JVerein-Tabellen.
 */
public class ScopedCheckedContextMenuItem extends CheckedContextMenuItem
{
  public enum ShortcutScope
  {
    GLOBAL, TABLE_FOCUS
  }

  private ShortcutScope shortcutScope = ShortcutScope.GLOBAL;

  public ScopedCheckedContextMenuItem(String text, Action action, String icon)
  {
    super(text, action, icon);
  }

  public void setShortcut(String shortcut, ShortcutScope scope)
  {
    if (scope == null)
    {
      throw new IllegalArgumentException("Shortcut scope must not be null");
    }
    super.setShortcut(shortcut);
    this.shortcutScope = scope;
  }

  @Override
  public void setShortcut(String shortcut)
  {
    setShortcut(shortcut, ShortcutScope.GLOBAL);
  }

  public ShortcutScope getShortcutScope()
  {
    return shortcutScope;
  }
}
