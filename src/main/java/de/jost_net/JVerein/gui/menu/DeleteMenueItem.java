package de.jost_net.JVerein.gui.menu;

import de.jost_net.JVerein.gui.action.DeleteAction;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.parts.CheckedContextMenuItem;
import de.willuhn.jameica.system.Application;

public class DeleteMenueItem extends CheckedContextMenuItem
{

  public DeleteMenueItem()
  {
    this(new DeleteAction());
  }

  public DeleteMenueItem(Action action)
  {
    super("Löschen", action, "user-trash-full.png");
    // Nur bei Jameica >= 2.13.0, da erst da der Fix mit überprüfung des Focuses
    // vorhanden ist.
    if (Application.getManifest().getVersion().compliesTo("2.13.0+"))
    {
      setShortcut("Del");
    }
  }
}
