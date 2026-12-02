package de.jost_net.JVerein.gui.navigation;

import java.rmi.RemoteException;
import java.util.HashMap;
import java.util.Map;

import de.jost_net.JVerein.gui.view.MainTableView;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.NavigationItem;
import de.willuhn.logging.Logger;

class JVereinShortcutNavigationItem extends JVereinNavigationItem
{
  private static final Map<Class<? extends AbstractView>, JVereinShortcutNavigationItem> ITEMS =
      new HashMap<>();

  private final EntryAction entryAction;

  <T extends AbstractView & MainTableView> JVereinShortcutNavigationItem(
      NavigationItem parent, String text, Class<T> viewClass, String icon)
  {
    this(parent, text, viewClass, icon, new EntryAction(viewClass));
  }

  private JVereinShortcutNavigationItem(NavigationItem parent, String text,
      Class<? extends AbstractView> viewClass, String icon, EntryAction action)
  {
    super(parent, text, action, icon);
    this.entryAction = action;
    ITEMS.put(viewClass, this);
  }

  static JVereinShortcutNavigationItem find(Class<? extends AbstractView> viewClass)
  {
    return ITEMS.get(viewClass);
  }

  boolean openFromShortcut() throws RemoteException
  {
    // Navigation.select invokes this item's action synchronously with the SWT event.
    entryAction.shortcut = true;
    entryAction.executed = false;
    try
    {
      GUI.getNavigation().select(getID());
      if (!entryAction.executed)
        Logger.warn("Navigationseintrag " + getID() + " konnte nicht geöffnet werden");
      return entryAction.executed;
    }
    finally
    {
      entryAction.shortcut = false;
    }
  }

  private static class EntryAction implements Action
  {
    private final Class<? extends AbstractView> viewClass;
    private boolean shortcut;
    private boolean executed;

    private EntryAction(Class<? extends AbstractView> viewClass)
    {
      this.viewClass = viewClass;
    }

    @Override
    public void handleAction(Object context)
    {
      boolean fromShortcut = shortcut;
      shortcut = false;
      executed = true;
      NavigationShortcutAction.open(viewClass, context, fromShortcut);
    }
  }
}
