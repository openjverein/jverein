package de.jost_net.JVerein.gui.navigation;

import de.jost_net.JVerein.gui.action.StartViewAction;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.NavigationItem;

class JVereinShortcutNavigationItem extends JVereinNavigationItem
{
  private final Class<? extends AbstractView> viewClass;

  JVereinShortcutNavigationItem(NavigationItem parent, String text,
                                Class<? extends AbstractView> viewClass, String icon)
  {
    super(parent, text, new StartViewAction(viewClass), icon);
    this.viewClass = viewClass;
  }

  Class<? extends AbstractView> getViewClass()
  {
    return viewClass;
  }
}
