using Popote.Services;
using Xunit;

namespace Popote.Tests;

public class StepParserTests
{
    [Fact]
    public void Parse_UneLigneParEtape_RetireLaNumerotation()
    {
        var steps = StepParser.Parse("1. Mélanger\n2. Cuire\n3) Servir");
        Assert.Equal(new[] { "Mélanger", "Cuire", "Servir" }, steps);
    }

    [Fact]
    public void Parse_IgnoreLesLignesVides()
    {
        Assert.Equal(new[] { "Étape" }, StepParser.Parse("  \n Étape \n   "));
    }

    [Theory]
    [InlineData("2-3 minutes de repos")]
    [InlineData("10 – 15 min au four")]
    [InlineData("1.5 L d'eau à bouillir")]
    public void Parse_GardeUnNombreQuiFaitPartieDuTexte(string step)
    {
        Assert.Equal(new[] { step }, StepParser.Parse(step));
        Assert.Equal(new[] { step }, StepParser.Parse("4. " + step));
        Assert.Equal(new[] { step }, RecipeTextFormat.Parse("# T\n## Étapes\n1. " + step).Recipe.Steps);
    }

    [Theory]
    [InlineData("1.Mélanger")]
    [InlineData("3 - Mélanger")]
    [InlineData("3) Mélanger")]
    public void Parse_RetireLesAutresNumerotations(string step)
        => Assert.Equal(new[] { "Mélanger" }, StepParser.Parse(step));

    [Fact]
    public void Parse_Null_RenvoieListeVide()
    {
        Assert.Empty(StepParser.Parse(null));
    }
}
