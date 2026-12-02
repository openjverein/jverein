package de.jost_net.JVerein.gui.navigation;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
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
  // Jameica stores its NavigationItem under this key on each navigation TreeItem.
  private static final String NAVIGATION_ITEM_KEY = "jameica.item.navigation";

  private final Class<? extends AbstractView> viewClass;

  <T extends AbstractView & MainTableView> NavigationShortcutAction(Class<T> viewClass)
  {
    this.viewClass = viewClass;
  }

  @Override
  public void handleAction(Object context)
  {
    GUI.startView(viewClass, null);
    AbstractView view = GUI.getCurrentView();
    if (!viewClass.isInstance(view))
      return;

    if (!select(GUI.getShell()))
      Logger.warn("Navigationseintrag für " + viewClass.getName() + " nicht gefunden");

    JVereinTablePart table = ((MainTableView) view).getMainTable();
    if (table != null && !table.focus())
      Logger.warn("Haupttabelle für " + viewClass.getName() + " konnte nicht fokussiert werden");
  }

  private boolean select(Composite parent)
  {
    for (Control control : parent.getChildren())
    {
      if (control instanceof Tree && select((Tree) control))
        return true;
      if (control instanceof Composite && select((Composite) control))
        return true;
    }
    return false;
  }

  private boolean select(Tree tree)
  {
    return select(tree, tree.getItems());
  }

  private boolean select(Tree tree, TreeItem[] items)
  {
    for (TreeItem item : items)
    {
      Object data = item.getData(NAVIGATION_ITEM_KEY);
      if (data instanceof JVereinShortcutNavigationItem
          && ((JVereinShortcutNavigationItem) data).getViewClass().equals(viewClass))
      {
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
        return true;
      }
      if (select(tree, item.getItems()))
        return true;
    }
    return false;
  }
}
