.class Lcom/smartisan/reader/activities/ComponentActivity$16;
.super Ljava/lang/Object;
.source "ComponentActivity.java"

# interfaces
.implements Landroid/view/View$OnClickListener;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/smartisan/reader/activities/ComponentActivity;->c(I)V
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic a:Lcom/smartisan/reader/activities/ComponentActivity;


# direct methods
.method constructor <init>(Lcom/smartisan/reader/activities/ComponentActivity;)V
    .locals 0

    .line 185
    iput-object p1, p0, Lcom/smartisan/reader/activities/ComponentActivity$16;->a:Lcom/smartisan/reader/activities/ComponentActivity;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public onClick(Landroid/view/View;)V
    .locals 2

    .line 188
    iget-object p1, p0, Lcom/smartisan/reader/activities/ComponentActivity$16;->a:Lcom/smartisan/reader/activities/ComponentActivity;

    const/4 v0, 0x0

    const/4 v1, 0x5

    invoke-virtual {p1, v0, v1}, Lcom/smartisan/reader/activities/ComponentActivity;->a(II)V

    return-void
.end method
