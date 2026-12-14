import 'package:material_ui/material_ui.dart';

const estlBlue = Color(0xFF003A8C);
const estlNavy = Color(0xFF001529);
const estlGold = Color(0xFFFAAD14);
const estlOnBlue = Color(0xFFD7E6FF);

const estlGradient = LinearGradient(
  begin: Alignment.topLeft,
  end: Alignment.bottomRight,
  colors: [estlNavy, estlBlue],
);

class EstlEmblem extends StatelessWidget {
  const EstlEmblem({super.key, this.size = 56});

  final double size;

  @override
  Widget build(BuildContext context) => DecoratedBox(
    decoration: BoxDecoration(
      color: Colors.white,
      borderRadius: BorderRadius.circular(size * .23),
    ),
    child: Padding(
      padding: EdgeInsets.all(size * .09),
      child: Image.asset(
        'assets/myestl_emblem.png',
        width: size,
        height: size,
        fit: BoxFit.contain,
        semanticLabel: 'Emblème de l’EST Laâyoune',
        cacheWidth: (size * MediaQuery.devicePixelRatioOf(context)).round(),
      ),
    ),
  );
}

ThemeData myEstlTheme(Brightness brightness) {
  final light = brightness == Brightness.light;
  final scheme =
      ColorScheme.fromSeed(
        seedColor: estlBlue,
        brightness: brightness,
      ).copyWith(
        primary: light ? estlBlue : const Color(0xFFAFC9FF),
        primaryContainer: light
            ? const Color(0xFFEAF2FF)
            : const Color(0xFF203B60),
        onPrimaryContainer: light ? estlBlue : const Color(0xFFD7E6FF),
        secondary: light ? const Color(0xFF805200) : estlGold,
        secondaryContainer: light
            ? const Color(0xFFFFF0D4)
            : const Color(0xFF442D13),
        onSecondaryContainer: light
            ? const Color(0xFF684100)
            : const Color(0xFFFFDB92),
        error: light ? const Color(0xFFB61923) : const Color(0xFFFFB4AB),
        surface: light ? Colors.white : const Color(0xFF12243A),
        outlineVariant: light
            ? const Color(0xFFDFE5EE)
            : const Color(0xFF455773),
      );
  final base = ThemeData(
    colorScheme: scheme,
    useMaterial3: true,
    fontFamily: 'Inter',
  );
  final fieldBorder = OutlineInputBorder(
    borderRadius: BorderRadius.circular(10),
    borderSide: BorderSide(color: scheme.outlineVariant),
  );
  const dock = Color(0xFFE0EBFD);

  return base.copyWith(
    scaffoldBackgroundColor: light ? const Color(0xFFF1F5FA) : estlNavy,
    textTheme: base.textTheme.copyWith(
      headlineSmall: base.textTheme.headlineSmall?.copyWith(
        fontSize: 20,
        fontWeight: FontWeight.w700,
      ),
      titleLarge: base.textTheme.titleLarge?.copyWith(
        fontSize: 20,
        fontWeight: FontWeight.w700,
      ),
      titleMedium: base.textTheme.titleMedium?.copyWith(
        fontSize: 16,
        fontWeight: FontWeight.w600,
      ),
      bodyMedium: base.textTheme.bodyMedium?.copyWith(
        fontSize: 14,
        height: 1.45,
      ),
      bodySmall: base.textTheme.bodySmall?.copyWith(fontSize: 12, height: 1.4),
    ),
    appBarTheme: AppBarTheme(
      backgroundColor: scheme.surface,
      foregroundColor: light ? estlNavy : Colors.white,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
      centerTitle: false,
      titleTextStyle: TextStyle(
        fontFamily: 'Inter',
        fontWeight: FontWeight.w700,
        fontSize: 20,
        color: light ? estlNavy : Colors.white,
      ),
    ),
    cardTheme: CardThemeData(
      color: scheme.surface,
      elevation: 0,
      margin: const EdgeInsets.symmetric(horizontal: 2, vertical: 4),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: scheme.outlineVariant),
      ),
    ),
    drawerTheme: DrawerThemeData(
      backgroundColor: scheme.surface,
      surfaceTintColor: Colors.transparent,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.horizontal(right: Radius.circular(22)),
      ),
    ),
    listTileTheme: ListTileThemeData(
      contentPadding: const EdgeInsets.symmetric(horizontal: 16),
      selectedColor: scheme.primary,
      selectedTileColor: scheme.primaryContainer,
    ),
    dialogTheme: DialogThemeData(
      backgroundColor: scheme.surface,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
    ),
    bottomSheetTheme: BottomSheetThemeData(
      backgroundColor: scheme.surface,
      showDragHandle: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
      ),
    ),
    dividerTheme: DividerThemeData(color: scheme.outlineVariant),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: light ? const Color(0xFFF7F9FC) : const Color(0xFF1B3049),
      border: fieldBorder,
      enabledBorder: fieldBorder,
      focusedBorder: fieldBorder.copyWith(
        borderSide: BorderSide(color: scheme.primary, width: 1.5),
      ),
      contentPadding: const EdgeInsets.symmetric(vertical: 14, horizontal: 14),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
        minimumSize: const Size(0, 48),
        textStyle: const TextStyle(
          fontFamily: 'Inter',
          fontWeight: FontWeight.w600,
        ),
      ),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: estlNavy,
      surfaceTintColor: Colors.transparent,
      indicatorColor: const Color(0xFF244868),
      elevation: 0,
      height: 68,
      labelTextStyle: WidgetStateProperty.resolveWith(
        (states) => TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          color: states.contains(WidgetState.selected) ? estlGold : dock,
        ),
      ),
      iconTheme: WidgetStateProperty.resolveWith(
        (states) => IconThemeData(
          color: states.contains(WidgetState.selected) ? estlGold : dock,
          size: 22,
        ),
      ),
    ),
  );
}
