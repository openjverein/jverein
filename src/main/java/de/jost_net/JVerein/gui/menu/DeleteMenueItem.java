package de.jost_net.JVerein.gui.menu;

import de.jost_net.JVerein.gui.action.DeleteAction;
import de.willuhn.jameica.gui.Action;

public class DeleteMenueItem extends ScopedCheckedContextMenuItem
{

  public DeleteMenueItem()
  {
    this(new DeleteAction());
  }

  public DeleteMenueItem(Action action)
  {
    super("Löschen", action, "user-trash-full.png");
    setShortcut("Del", ShortcutScope.TABLE_FOCUS);
  }
}
