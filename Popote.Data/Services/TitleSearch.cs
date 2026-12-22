using System.Globalization;

namespace Popote.Services;

// Recherche par titre sans tenir compte de la casse ni des accents (« crepe » trouve « Crêpes »).
// En mémoire : instr() de SQLite distingue la casse, lower() ignore les lettres non ASCII.
public static class TitleSearch
{
    private static readonly CompareInfo Fr = CultureInfo.GetCultureInfo("fr-FR").CompareInfo;

    public static bool Matches(string title, string search)
        => Fr.IndexOf(title, search.Trim(), CompareOptions.IgnoreCase | CompareOptions.IgnoreNonSpace) >= 0;
}
