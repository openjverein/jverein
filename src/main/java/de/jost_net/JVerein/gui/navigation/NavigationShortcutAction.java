package de.jost_net.JVerein.gui.navigation;

import java.rmi.RemoteException;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;

import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.MainTableView;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.logging.Logger;

class NavigationShortcutAction implements Action
{
  private final Class<? extends AbstractView> viewClass;

  <T extends AbstractView & MainTableView> NavigationShortcutAction(
      Class<T> viewClass)
  {
    this.viewClass = viewClass;
  }

  @Override
  public void handleAction(Object context)
  {
    JVereinShortcutNavigationItem item = JVereinShortcutNavigationItem.find(viewClass);
    if (item == null)
    {
      Logger.warn("Navigationseintrag für " + viewClass.getName()
          + " nicht gefunden");
      open(viewClass, null, true);
      return;
    }

    try
    {
      if (!item.openFromShortcut())
        open(viewClass, null, true);
    }
    catch (RemoteException e)
    {
      Logger.error("Navigationseintrag für " + viewClass.getName()
          + " konnte nicht geöffnet werden", e);
      open(viewClass, null, true);
    }
  }

  static void open(Class<? extends AbstractView> viewClass, Object context,
      boolean shortcut)
  {
    GUI.startView(viewClass, null);
    AbstractView view = GUI.getCurrentView();
    if (!shortcut || !viewClass.isInstance(view))
      return;

    if (context instanceof Event && ((Event) context).item instanceof TreeItem)
    {
      TreeItem item = (TreeItem) ((Event) context).item;
      Tree tree = item.getParent();
      for (TreeItem parent = item.getParentItem(); parent != null;
          parent = parent.getParentItem())
      {
        if (!parent.getExpanded())
        {
          parent.setExpanded(true);
          Event event = new Event();
          event.item = parent;
          tree.notifyListeners(SWT.Expand, event);
        }
      }
      tree.setSelection(item);
      tree.showItem(item);
    }
    else
    {
      Logger.warn("Navigationseintrag für " + viewClass.getName()
          + " konnte nicht ausgewählt werden");
    }

    JVereinTablePart table = ((MainTableView) view).getMainTable();
    if (table != null && !table.focus())
      Logger.warn("Haupttabelle für " + viewClass.getName()
          + " konnte nicht fokussiert werden");
  }
}
