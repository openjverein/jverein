package de.jost_net.JVerein.gui.parts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Path;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.DisposeListener;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Listener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.gui.menu.DeleteMenueItem;
import de.jost_net.JVerein.gui.menu.ScopedCheckedContextMenuItem;
import de.jost_net.JVerein.gui.menu.ScopedCheckedContextMenuItem.ShortcutScope;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.parts.AbstractTablePart;
import de.willuhn.jameica.gui.parts.ContextMenu;
import de.willuhn.jameica.gui.parts.ContextMenuItem;
import de.willuhn.jameica.gui.parts.table.Feature;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Config;
import de.willuhn.jameica.system.Platform;

class TableShortcutFeatureTest
{
  @Test
  void tablePartFocusesOnlyAnAvailableControl(@TempDir Path tempDir)
      throws Exception
  {
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    JVereinTablePart part;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = Mockito.mock(JVereinTablePart.class, Mockito.CALLS_REAL_METHODS);
    }
    Control control = mock(Control.class);
    when(control.setFocus()).thenReturn(true);
    assertFalse(part.focus());

    Field field = JVereinTablePart.class.getDeclaredField("tableControl");
    field.setAccessible(true);
    field.set(part, control);
    assertTrue(part.focus());
    verify(control).setFocus();

    when(control.isDisposed()).thenReturn(true);
    assertFalse(part.focus());
    verify(control, Mockito.times(1)).setFocus();
  }

  @Test
  void deleteMenuItemDeclaresTableFocusScope()
  {
    Platform platform = mock(Platform.class);
    when(platform.mapSWTShortcut("Del")).thenReturn("Del");
    when(platform.mapSWTShortcut("ALT+G")).thenReturn("ALT+G");
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class);
        MockedStatic<SWTUtil> swt = Mockito.mockStatic(SWTUtil.class))
    {
      application.when(Application::getPlatform).thenReturn(platform);
      DeleteMenueItem item = new DeleteMenueItem(mock(Action.class));
      assertEquals("Del", item.getShortcut());
      assertEquals(ShortcutScope.TABLE_FOCUS, item.getShortcutScope());
      item.setShortcut("ALT+G");
      assertEquals(ShortcutScope.GLOBAL, item.getShortcutScope());
      assertThrows(IllegalArgumentException.class,
          () -> item.setShortcut("Del", null));
      assertEquals("ALT+G", item.getShortcut());
      assertEquals(ShortcutScope.GLOBAL, item.getShortcutScope());
    }
  }

  @Test
  void deleteShortcutRequiresTableFocusAndSelection(@TempDir Path tempDir)
      throws Exception
  {
    Control table = mock(Control.class);
    AbstractTablePart part;
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = mock(AbstractTablePart.class);
    }
    Action action = mock(Action.class);
    Object selection = new Object();
    Platform platform = mock(Platform.class);
    when(platform.mapSWTShortcut("Del")).thenReturn("Del");
    DeleteMenueItem item;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class);
        MockedStatic<SWTUtil> swt = Mockito.mockStatic(SWTUtil.class))
    {
      application.when(Application::getPlatform).thenReturn(platform);
      item = new DeleteMenueItem(action);
    }
    when(part.getSelection()).thenReturn(selection);

    ContextMenu submenu = new ContextMenu();
    submenu.addItem(item);
    ContextMenu menu = new ContextMenu();
    menu.addMenu(submenu);
    Feature.Context context = new Feature.Context();
    context.control = table;
    context.menu = menu;
    context.part = part;
    TableShortcutFeature feature = new TableShortcutFeature();
    assertTrue(feature.onEvent(Feature.Event.PAINT));
    assertFalse(feature.onEvent(Feature.Event.REFRESH));
    feature.handleEvent(Feature.Event.PAINT, context);
    feature.handleEvent(Feature.Event.PAINT, context);

    ArgumentCaptor<Listener> captor = ArgumentCaptor.forClass(Listener.class);
    verify(table).addListener(org.mockito.ArgumentMatchers.eq(SWT.KeyUp),
        captor.capture());
    Listener listener = captor.getValue();
    org.eclipse.swt.widgets.Event key = new org.eclipse.swt.widgets.Event();
    key.keyCode = SWT.DEL;

    listener.handleEvent(key);
    verify(action, never()).handleAction(selection);

    when(table.isFocusControl()).thenReturn(true);
    key.stateMask = SWT.CTRL;
    listener.handleEvent(key);
    key.stateMask = 0;
    key.keyCode = SWT.BS;
    listener.handleEvent(key);
    verify(action, never()).handleAction(selection);

    key.keyCode = SWT.DEL;
    listener.handleEvent(key);
    verify(action).handleAction(selection);

    when(part.getSelection()).thenReturn(null);
    listener.handleEvent(key);
    verify(action, never()).handleAction(null);
    verify(action).handleAction(selection);
  }

  @Test
  void disabledMenuItemDoesNotExecute(@TempDir Path tempDir) throws Exception
  {
    Control table = mock(Control.class);
    when(table.isFocusControl()).thenReturn(true);
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    AbstractTablePart part;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = mock(AbstractTablePart.class);
    }
    Object selection = new Object();
    when(part.getSelection()).thenReturn(selection);
    Action action = mock(Action.class);
    ScopedCheckedContextMenuItem item = mock(ScopedCheckedContextMenuItem.class);
    when(item.getAction()).thenReturn(action);
    when(item.getShortcut()).thenReturn("Del");
    when(item.getShortcutScope()).thenReturn(ShortcutScope.TABLE_FOCUS);
    ContextMenu menu = new ContextMenu();
    menu.addItem(item);
    Feature.Context context = new Feature.Context();
    context.control = table;
    context.menu = menu;
    context.part = part;
    new TableShortcutFeature().handleEvent(Feature.Event.PAINT, context);

    ArgumentCaptor<Listener> captor = ArgumentCaptor.forClass(Listener.class);
    verify(table).addListener(org.mockito.ArgumentMatchers.eq(SWT.KeyUp),
        captor.capture());
    org.eclipse.swt.widgets.Event key = new org.eclipse.swt.widgets.Event();
    key.keyCode = SWT.DEL;
    captor.getValue().handleEvent(key);
    verify(item).isEnabledFor(selection);
    verify(action, never()).handleAction(selection);
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void otherShortcutsRemainGlobalAndAreRemovedOnDispose(boolean explicitScope,
      @TempDir Path tempDir) throws Exception
  {
    Control table = mock(Control.class);
    Display display = mock(Display.class);
    when(table.getDisplay()).thenReturn(display);
    Config config = mock(Config.class);
    when(config.getConfigDir()).thenReturn(tempDir.toString());
    AbstractTablePart part;
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getConfig).thenReturn(config);
      part = mock(AbstractTablePart.class);
    }

    Action action = mock(Action.class);
    ContextMenuItem item;
    if (explicitScope)
    {
      ScopedCheckedContextMenuItem scoped = mock(ScopedCheckedContextMenuItem.class);
      when(scoped.getShortcutScope()).thenReturn(ShortcutScope.GLOBAL);
      item = scoped;
    }
    else
    {
      item = mock(ContextMenuItem.class);
    }
    Object selection = new Object();
    when(item.getAction()).thenReturn(action);
    when(item.getShortcut()).thenReturn("ALT+G");
    when(item.isEnabledFor(selection)).thenReturn(true);
    when(part.getSelection()).thenReturn(selection);
    ContextMenu menu = new ContextMenu();
    menu.addItem(item);
    Feature.Context context = new Feature.Context();
    context.control = table;
    context.menu = menu;
    context.part = part;
    new TableShortcutFeature().handleEvent(Feature.Event.PAINT, context);

    ArgumentCaptor<Listener> captor = ArgumentCaptor.forClass(Listener.class);
    verify(display).addFilter(org.mockito.ArgumentMatchers.eq(SWT.KeyUp),
        captor.capture());
    org.eclipse.swt.widgets.Event key = new org.eclipse.swt.widgets.Event();
    key.stateMask = SWT.ALT;
    key.keyCode = 'g';
    captor.getValue().handleEvent(key);
    verify(action).handleAction(selection);
    verify(table, never()).addListener(org.mockito.ArgumentMatchers.eq(SWT.KeyUp),
        org.mockito.ArgumentMatchers.any());

    ArgumentCaptor<DisposeListener> dispose = ArgumentCaptor
        .forClass(DisposeListener.class);
    verify(table).addDisposeListener(dispose.capture());
    dispose.getValue().widgetDisposed(mock(DisposeEvent.class));
    verify(display).removeFilter(SWT.KeyUp, captor.getValue());
  }
}
