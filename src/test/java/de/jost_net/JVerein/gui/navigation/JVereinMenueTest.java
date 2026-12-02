package de.jost_net.JVerein.gui.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.eclipse.jface.bindings.keys.KeyStroke;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.AbrechnungAction;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.action.NewAction;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.AbrechnungslaufListeView;
import de.jost_net.JVerein.gui.view.BuchungListeView;
import de.jost_net.JVerein.gui.view.MitgliedListeView;
import de.willuhn.datasource.GenericIterator;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.Item;
import de.willuhn.jameica.gui.MenuItem;
import de.willuhn.jameica.gui.Navigation;
import de.willuhn.jameica.gui.NavigationItem;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;

class JVereinMenueTest {
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void viewShortcutsOpenTheirCorrespondingLists(boolean documentStorage,
            @TempDir Path tempDir)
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
                settings.when(() -> Einstellungen.getEinstellung(Property.DOKUMENTENSPEICHERUNG))
                        .thenReturn(documentStorage);
                new JVereinMenue().extend(root);
                ArgumentCaptor<Item> items = ArgumentCaptor.forClass(Item.class);
                verify(root, Mockito.atLeastOnce()).addChild(items.capture());
                Set<String> expectedShortcuts = Set.of("ALT+M", "ALT+B", "ALT+A",
                        "CTRL+ALT+M", "CTRL+ALT+B", "CTRL+ALT+A");
                Map<String, MenuItem> shortcuts = new HashMap<>();
                for (Item child : items.getAllValues()) {
                    if (child instanceof MenuItem) {
                        MenuItem item = (MenuItem) child;
                        String shortcut = item.getShortcut();
                        if (shortcut != null && expectedShortcuts.contains(shortcut)) {
                            assertNull(shortcuts.put(shortcut, item),
                                    "Shortcut mehrfach vergeben: " + shortcut);
                        }
                    }
                }

                for (String shortcut : expectedShortcuts) {
                    assertNotNull(shortcuts.get(shortcut), "Shortcut fehlt: " + shortcut);
                }
                assertInstanceOf(MitgliedDetailAction.class, shortcuts.get("ALT+M").getAction());
                assertInstanceOf(NewAction.class, shortcuts.get("ALT+B").getAction());
                assertInstanceOf(AbrechnungAction.class, shortcuts.get("ALT+A").getAction());
                for (String shortcut : new String[]{"CTRL+ALT+M", "CTRL+ALT+B",
                        "CTRL+ALT+A"}) {
                    KeyStroke key = KeyStroke.getInstance(shortcut);
                    assertEquals(SWT.CTRL | SWT.ALT, key.getModifierKeys());
                }

                Tree tree = mock(Tree.class);
                TreeItem folder = mock(TreeItem.class);
                TreeItem member = mock(TreeItem.class);
                TreeItem booking = mock(TreeItem.class);
                TreeItem billing = mock(TreeItem.class);
                NavigationItem navigation = new JVereinNavigationItem(null, "JVerein", null);
                new JVereinNavigation().extend(navigation);
                Map<String, JVereinShortcutNavigationItem> navigationItems = new HashMap<>();
                collectShortcutItems(navigation, navigationItems);
                Map<String, TreeItem> treeItems = new HashMap<>();
                treeItems.put(JVereinShortcutNavigationItem.find(MitgliedListeView.class).getID(), member);
                treeItems.put(JVereinShortcutNavigationItem.find(BuchungListeView.class).getID(), booking);
                treeItems.put(JVereinShortcutNavigationItem.find(AbrechnungslaufListeView.class).getID(), billing);
                Mockito.when(member.getParentItem()).thenReturn(folder);
                Mockito.when(booking.getParentItem()).thenReturn(folder);
                Mockito.when(billing.getParentItem()).thenReturn(folder);
                Mockito.when(member.getParent()).thenReturn(tree);
                Mockito.when(booking.getParent()).thenReturn(tree);
                Mockito.when(billing.getParent()).thenReturn(tree);
                Navigation jameicaNavigation = mock(Navigation.class);
                gui.when(GUI::getNavigation).thenReturn(jameicaNavigation);
                Mockito.doAnswer(invocation -> {
                    String id = invocation.getArgument(0);
                    Event event = new Event();
                    event.item = treeItems.get(id);
                    navigationItems.get(id).getAction().handleAction(event);
                    return null;
                }).when(jameicaNavigation).select(Mockito.anyString());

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

                gui.when(GUI::getCurrentView).thenReturn(bookingView);
                Event ordinaryNavigation = new Event();
                ordinaryNavigation.item = booking;
                JVereinShortcutNavigationItem.find(BuchungListeView.class)
                        .getAction().handleAction(ordinaryNavigation);
                verify(bookingTable, Mockito.times(1)).focus();
                verify(tree, Mockito.times(1)).setSelection(booking);

                Mockito.doNothing().when(jameicaNavigation).select(Mockito.anyString());
                shortcuts.get("CTRL+ALT+B").getAction().handleAction(null);
                gui.verify(() -> GUI.startView(BuchungListeView.class, null), Mockito.times(3));
                verify(bookingTable, Mockito.times(2)).focus();
            }
        }

    }

    private static void collectShortcutItems(Item parent,
            Map<String, JVereinShortcutNavigationItem> items) throws Exception {
        GenericIterator<?> children = parent.getChildren();
        while (children.hasNext()) {
            Item child = (Item) children.next();
            if (child instanceof JVereinShortcutNavigationItem) {
                JVereinShortcutNavigationItem shortcut = (JVereinShortcutNavigationItem) child;
                items.put(shortcut.getID(), shortcut);
            }
            collectShortcutItems(child, items);
        }
    }
}
