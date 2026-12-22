using Popote.Models;
using Popote.Services;
using Xunit;

namespace Popote.Tests;

public class ShoppingListBuilderTests
{
    private static RecipeIngredient Line(string name, string? aisle, double qty, string? unit)
        => new()
        {
            Ingredient = new Ingredient { Name = name, Aisle = aisle },
            Quantity = qty,
            Unit = unit
        };

    [Fact]
    public void Aggregate_MemeIngredientMemeUnite_EstSomme()
    {
        var result = ShoppingListBuilder.Aggregate(new[]
        {
            Line("Farine", "Épicerie", 100, "g"),
            Line("Farine", "Épicerie", 150, "g"),
        });

        var farine = Assert.Single(result);
        Assert.Equal(250, farine.Quantity);
        Assert.Equal("g", farine.Unit);
        Assert.Equal("Épicerie", farine.Aisle);
    }

    [Fact]
    public void ForMeals_RecettePrevueDeuxFois_CompteDeuxFois()
    {
        var farine = Line("Farine", "Épicerie", 100, "g");
        farine.RecipeId = 1;
        var lait = Line("Lait", "Crèmerie", 20, "cl");
        lait.RecipeId = 2;

        var result = ShoppingListBuilder.ForMeals(new[] { 1, 2, 1 }, new[] { farine, lait });

        Assert.Equal(200, result.Single(i => i.Name == "Farine").Quantity);
        Assert.Equal(20, result.Single(i => i.Name == "Lait").Quantity);
    }

    [Fact]
    public void Aggregate_UnitesDifferentes_RestentSeparees()
    {
        var result = ShoppingListBuilder.Aggregate(new[]
        {
            Line("Lait", "Crèmerie", 200, "ml"),
            Line("Lait", "Crèmerie", 1, "L"),
        });

        Assert.Equal(2, result.Count);
    }

    [Fact]
    public void Aggregate_RayonAbsent_TombeDansDivers()
    {
        var result = ShoppingListBuilder.Aggregate(new[] { Line("Sel", null, 5, "g") });
        Assert.Equal("Divers", Assert.Single(result).Aisle);
    }

    [Fact]
    public void Aggregate_TriParNom_DansUnMemeRayon()
    {
        var result = ShoppingListBuilder.Aggregate(new[]
        {
            Line("Farine", "Épicerie", 100, "g"),
            Line("Cacao", "Épicerie", 10, "g"),
        });

        Assert.Equal(new[] { "Cacao", "Farine" }, result.Select(r => r.Name).ToArray());
    }
}
