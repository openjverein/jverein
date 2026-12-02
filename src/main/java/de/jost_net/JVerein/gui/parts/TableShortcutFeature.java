package de.jost_net.JVerein.gui.parts;

import java.util.List;

import org.eclipse.jface.bindings.keys.KeyStroke;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Listener;

import de.jost_net.JVerein.gui.menu.ScopedCheckedContextMenuItem;
import de.jost_net.JVerein.gui.menu.ScopedCheckedContextMenuItem.ShortcutScope;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.parts.ContextMenu;
import de.willuhn.jameica.gui.parts.ContextMenuItem;
import de.willuhn.jameica.gui.parts.table.Feature;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.jameica.messaging.StatusBarMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ApplicationException;

class TableShortcutFeature implements Feature
{
  private boolean applied;

  @Override
  public boolean onEvent(Event event)
  {
    return event == Event.PAINT;
  }

  @Override
  public void handleEvent(Event event, Context context)
  {
    if (applied || context.control == null || context.menu == null)
    {
      return;
    }

    applied = true;
    applyShortcuts(context, context.menu.getItems());
  }

  private void applyShortcuts(Context context, List<?> items)
  {
    for (Object item : items)
    {
      if (item instanceof ContextMenu menu)
      {
        applyShortcuts(context, menu.getItems());
      }
      else if (item instanceof ContextMenuItem menuItem
          && !menuItem.isSeparator())
      {
        Action action = menuItem.getAction();
        KeyStroke shortcut = SWTUtil.getKeyStroke(menuItem.getShortcut());
        if (action == null || shortcut == null)
        {
          continue;
        }

        int key = shortcut.getNaturalKey();
        int naturalKey = Character.isLetter(key) ? Character.toLowerCase(key)
            : key;
        boolean tableFocus = menuItem instanceof ScopedCheckedContextMenuItem scoped
            && scoped.getShortcutScope() == ShortcutScope.TABLE_FOCUS;
        Listener listener = keyEvent -> {
          if ((tableFocus && !context.control.isFocusControl())
              || keyEvent.stateMask != shortcut.getModifierKeys()
              || keyEvent.keyCode != naturalKey)
          {
            return;
          }

          Object selection = context.part.getSelection();
          if (selection != null && menuItem.isEnabledFor(selection))
          {
            try
            {
              action.handleAction(selection);
            }
            catch (ApplicationException e)
            {
              Application.getMessagingFactory().sendMessage(
                  new StatusBarMessage(e.getMessage(),
                      StatusBarMessage.TYPE_ERROR));
            }
          }
        };
        if (tableFocus)
        {
          context.control.addListener(SWT.KeyUp, listener);
        }
        else
        {
          Display display = context.control.getDisplay();
          display.addFilter(SWT.KeyUp, listener);
          context.control.addDisposeListener(e -> display.removeFilter(SWT.KeyUp,
              listener));
        }
      }
    }
  }
}
