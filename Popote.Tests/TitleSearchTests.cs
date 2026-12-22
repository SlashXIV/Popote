using Popote.Services;

namespace Popote.Tests;

public class TitleSearchTests
{
    [Theory]
    [InlineData("Tarte aux pommes", "tarte", true)]
    [InlineData("Crêpes de la Chandeleur", "crepe", true)]
    [InlineData("Éclair au café", " éclair ", true)]
    [InlineData("Gratin", "tarte", false)]
    public void Cherche_sans_casse_ni_accents(string title, string search, bool expected)
        => Assert.Equal(expected, TitleSearch.Matches(title, search));
}
