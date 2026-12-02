package de.jost_net.JVerein.gui.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.jface.bindings.keys.KeyStroke;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.AbrechnungslaufListeView;
import de.jost_net.JVerein.gui.view.BuchungListeView;
import de.jost_net.JVerein.gui.view.MitgliedListeView;
import de.willuhn.datasource.GenericIterator;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.Item;
import de.willuhn.jameica.gui.MenuItem;
import de.willuhn.jameica.gui.NavigationItem;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;

class JVereinMenueTest {
    @Test
    void viewShortcutsOpenTheirCorrespondingLists(@TempDir Path tempDir)
            throws Exception {
        MenuItem root = mock(MenuItem.class);
        Config config = mock(Config.class);
        Mockito.when(config.getConfigDir()).thenReturn(tempDir.toString());
        try (MockedStatic<Einstellungen> settings = Mockito
                .mockStatic(Einstellungen.class);
             MockedStatic<Application> application = Mockito
                     .mockStatic(Application.class)) {
            application.when(Application::getConfig).thenReturn(config);
            try (MockedStatic<GUI> gui = Mockito.mockStatic(GUI.class)) {
                settings.when(() -> Einstellungen.getEinstellung(Mockito.any(Property.class)))
                        .thenReturn(false);
                new JVereinMenue().extend(root);
                ArgumentCaptor<Item> items = ArgumentCaptor.forClass(Item.class);
                verify(root, Mockito.atLeastOnce()).addChild(items.capture());
                Map<String, JVereinMenueItem> shortcuts = new HashMap<>();
                for (Item child : items.getAllValues()) {
                    JVereinMenueItem item = (JVereinMenueItem) child;
                    if (item.getShortcut() != null) {
                        shortcuts.put(item.getShortcut(), item);
                    }
                }

                assertEquals(6, shortcuts.size());
                assertNotNull(shortcuts.get("ALT+M"));
                assertNotNull(shortcuts.get("ALT+B"));
                assertNotNull(shortcuts.get("ALT+A"));
                for (String shortcut : new String[]{"CTRL+ALT+M", "CTRL+ALT+B",
                        "CTRL+ALT+A"}) {
                    KeyStroke key = KeyStroke.getInstance(shortcut);
                    assertEquals(SWT.CTRL | SWT.ALT, key.getModifierKeys());
                }

                Shell shell = mock(Shell.class);
                Tree tree = mock(Tree.class);
                TreeItem folder = mock(TreeItem.class);
                TreeItem member = mock(TreeItem.class);
                TreeItem booking = mock(TreeItem.class);
                TreeItem billing = mock(TreeItem.class);
                NavigationItem navigation = new JVereinNavigationItem(null, "JVerein", null);
                new JVereinNavigation().extend(navigation);
                Map<Class<?>, JVereinShortcutNavigationItem> navigationItems = new HashMap<>();
                collectShortcutItems(navigation, navigationItems);
                assertEquals(3, navigationItems.size());
                assertEquals("Mitglieder", navigationItems.get(MitgliedListeView.class).getName());
                assertEquals("Buchungen", navigationItems.get(BuchungListeView.class).getName());
                assertEquals("Abrechnungsläufe", navigationItems.get(AbrechnungslaufListeView.class).getName());
                Mockito.when(shell.getChildren()).thenReturn(new Control[]{tree});
                Mockito.when(tree.getItems()).thenReturn(new TreeItem[]{folder});
                Mockito.when(folder.getItems()).thenReturn(new TreeItem[]{member, booking, billing});
                Mockito.when(member.getItems()).thenReturn(new TreeItem[0]);
                Mockito.when(booking.getItems()).thenReturn(new TreeItem[0]);
                Mockito.when(billing.getItems()).thenReturn(new TreeItem[0]);
                Mockito.when(member.getParentItem()).thenReturn(folder);
                Mockito.when(booking.getParentItem()).thenReturn(folder);
                Mockito.when(billing.getParentItem()).thenReturn(folder);
                Mockito.when(member.getData("jameica.item.navigation")).thenReturn(
                        navigationItems.get(MitgliedListeView.class));
                Mockito.when(booking.getData("jameica.item.navigation")).thenReturn(
                        navigationItems.get(BuchungListeView.class));
                Mockito.when(billing.getData("jameica.item.navigation")).thenReturn(
                        navigationItems.get(AbrechnungslaufListeView.class));
                gui.when(GUI::getShell).thenReturn(shell);

                JVereinTablePart memberTable = mock(JVereinTablePart.class);
                JVereinTablePart bookingTable = mock(JVereinTablePart.class);
                JVereinTablePart billingTable = mock(JVereinTablePart.class);
                Mockito.when(memberTable.focus()).thenReturn(true);
                Mockito.when(bookingTable.focus()).thenReturn(true);
                Mockito.when(billingTable.focus()).thenReturn(true);
                MitgliedListeView memberView = mock(MitgliedListeView.class);
                BuchungListeView bookingView = mock(BuchungListeView.class);
                AbrechnungslaufListeView billingView = mock(AbrechnungslaufListeView.class);
                Mockito.when(memberView.getMainTable()).thenReturn(memberTable);
                Mockito.when(bookingView.getMainTable()).thenReturn(bookingTable);
                Mockito.when(billingView.getMainTable()).thenReturn(billingTable);
                gui.when(GUI::getCurrentView).thenReturn(memberView);
                shortcuts.get("CTRL+ALT+M").getAction().handleAction(null);
                gui.verify(() -> GUI.startView(MitgliedListeView.class, null));
                verify(folder).setExpanded(true);
                verify(tree).notifyListeners(Mockito.eq(SWT.Expand),
                        Mockito.argThat(event -> event.item == folder));
                verify(tree).setSelection(member);
                verify(tree).showItem(member);
                verify(memberTable).focus();

                Mockito.when(folder.getExpanded()).thenReturn(true);
                gui.when(GUI::getCurrentView).thenReturn(bookingView);
                shortcuts.get("CTRL+ALT+B").getAction().handleAction(null);
                gui.verify(() -> GUI.startView(BuchungListeView.class, null));
                verify(tree).setSelection(booking);
                verify(tree).showItem(booking);
                verify(bookingTable).focus();

                gui.when(GUI::getCurrentView).thenReturn(billingView);
                shortcuts.get("CTRL+ALT+A").getAction().handleAction(null);
                gui.verify(() -> GUI.startView(AbrechnungslaufListeView.class, null));
                verify(tree).setSelection(billing);
                verify(tree).showItem(billing);
                verify(billingTable).focus();

                // A cancelled view change must leave the navigation selection alone.
                shortcuts.get("CTRL+ALT+M").getAction().handleAction(null);
                verify(tree, Mockito.times(1)).setSelection(member);
                verify(memberTable, Mockito.times(1)).focus();
                verify(tree, never()).setSelection(folder);

                Mockito.when(memberView.getMainTable()).thenReturn(null);
                gui.when(GUI::getCurrentView).thenReturn(memberView);
                shortcuts.get("CTRL+ALT+M").getAction().handleAction(null);
                verify(memberTable, Mockito.times(1)).focus();
            }
        }

    }

    private static void collectShortcutItems(Item parent,
            Map<Class<?>, JVereinShortcutNavigationItem> items) throws Exception {
        GenericIterator<?> children = parent.getChildren();
        while (children.hasNext()) {
            Item child = (Item) children.next();
            if (child instanceof JVereinShortcutNavigationItem) {
                JVereinShortcutNavigationItem shortcut = (JVereinShortcutNavigationItem) child;
                items.put(shortcut.getViewClass(), shortcut);
            }
            collectShortcutItems(child, items);
        }
    }
}
